package ru.mipt.carebridge.calendar;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CalendarEventService {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final CircleRepository circles;
    private final PermissionMatrix permissions;

    public CalendarEventService(
            JdbcTemplate jdbc, UserRepository users,
            CircleRepository circles, PermissionMatrix permissions
    ) {
        this.jdbc = jdbc;
        this.users = users;
        this.circles = circles;
        this.permissions = permissions;
    }

    public List<CalendarOccurrence> list(UUID circleId, String email, Instant from, Instant to) {
        access(circleId, email);
        if (from == null || to == null || !to.isAfter(from)
                || to.isAfter(from.plus(366, ChronoUnit.DAYS))) {
            throw badRequest("Период должен быть положительным и не больше 366 дней");
        }

        ZoneId zone = zone(circleId);
        List<CalendarOccurrence> result = new ArrayList<>();
        for (CalendarEventResponse event : readEvents(circleId, from, to)) {
            result.addAll(CalendarRecurrence.expand(event, zone, from, to));
        }
        result.sort(Comparator.comparing(CalendarOccurrence::startAt)
                .thenComparing(CalendarOccurrence::id));
        return result;
    }

    public CalendarEventResponse get(UUID circleId, UUID eventId, String email) {
        access(circleId, email);
        return load(circleId, eventId);
    }

    @Transactional
    public CalendarEventResponse create(UUID circleId, String email, CalendarEventRequest request) {
        Actor actor = access(circleId, email);
        canCreate(actor.role());
        validate(circleId, request);
        UUID id = UUID.randomUUID();
        write(id, circleId, actor.userId(), request, true);
        replaceParticipants(id, request.participantIds());
        return load(circleId, id);
    }

    @Transactional
    public CalendarEventResponse update(
            UUID circleId, UUID eventId, String email, CalendarEventRequest request
    ) {
        Actor actor = access(circleId, email);
        CalendarEventResponse old = loadLocked(circleId, eventId);
        canEdit(actor, old);
        validate(circleId, request);
        cancelPendingReminders(eventId);
        write(eventId, circleId, old.createdBy(), request, false);
        replaceParticipants(eventId, request.participantIds());
        return load(circleId, eventId);
    }

    @Transactional
    public void delete(UUID circleId, UUID eventId, String email) {
        Actor actor = access(circleId, email);
        CalendarEventResponse old = loadLocked(circleId, eventId);
        canEdit(actor, old);
        cancelPendingReminders(eventId);
        jdbc.update("DELETE FROM events WHERE id = ? AND circle_id = ?", eventId, circleId);
    }

    private void cancelPendingReminders(UUID eventId) {
        jdbc.update("""
                UPDATE notifications SET delivery_status = 'SKIPPED'
                WHERE channel = 'TELEGRAM' AND delivery_status = 'PENDING'
                  AND event_key LIKE ?
                """, "calendar:" + eventId + ":%");
    }

    private Actor access(UUID circleId, String email) {
        UUID userId = users.findByEmail(email)
                .orElseThrow(UserNotFoundException::new).getId();
        CircleRole role = permissions.require(
                circleId, userId, PermissionMatrix.Section.CIRCLE, PermissionMatrix.Action.READ
        );
        return new Actor(userId, role);
    }

    ZoneId zone(UUID circleId) {
        return ZoneId.of(circles.findById(circleId)
                .orElseThrow(CircleNotFoundException::new).getTimeZone());
    }

    private void canCreate(CircleRole role) {
        if (role == CircleRole.RECIPIENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Подопечный может только читать календарь");
        }
    }

    private void canEdit(Actor actor, CalendarEventResponse event) {
        canCreate(actor.role());
        if (actor.role() == CircleRole.CAREGIVER && !event.createdBy().equals(actor.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Сиделка может менять только свои события");
        }
    }

    private void validate(UUID circleId, CalendarEventRequest request) {
        // end = start — событие без длительности
        if (request.endAt().isBefore(request.startAt())
                || request.endAt().isAfter(request.startAt().plus(30, ChronoUnit.DAYS))) {
            throw badRequest("Некорректное время события");
        }
        CalendarEventRequest.Recurrence rule = request.recurrence();
        if (rule != null) {
            if (rule.type() == null) {
                throw badRequest("Укажите тип повторения");
            }
            if (rule.type() == CalendarEventRequest.Recurrence.Type.WEEKLY
                    && (rule.daysOfWeek() == null || rule.daysOfWeek().isEmpty()
                    || rule.intervalDays() != null)) {
                throw badRequest("Укажите дни недели");
            }
            if (rule.type() == CalendarEventRequest.Recurrence.Type.INTERVAL
                    && (rule.intervalDays() == null
                    || rule.intervalDays() < 1 || rule.intervalDays() > 365
                    || (rule.daysOfWeek() != null && !rule.daysOfWeek().isEmpty()))) {
                throw badRequest("Интервал должен быть от 1 до 365 дней");
            }
            if (rule.until() != null
                    && rule.until().isBefore(request.startAt().atZone(zone(circleId)).toLocalDate())) {
                throw badRequest("Дата окончания повторения раньше начала события");
            }
        }

        List<UUID> participants = request.participantIds() == null
                ? List.of() : request.participantIds();
        if (participants.stream().anyMatch(Objects::isNull)
                || participants.size() > 100
                || participants.size() != participants.stream().distinct().count()) {
            throw badRequest("Некорректный список участников");
        }
        for (UUID participant : participants) {
            Integer count = jdbc.queryForObject(
                    "SELECT count(*) FROM circle_members WHERE circle_id = ? AND user_id = ?",
                    Integer.class, circleId, participant
            );
            if (count == null || count == 0) {
                throw badRequest("Участник не входит в круг");
            }
        }
    }

    private void write(
            UUID id, UUID circleId, UUID creator,
            CalendarEventRequest request, boolean create
    ) {
        CalendarEventRequest.Recurrence rule = request.recurrence();
        String type = rule == null ? null : rule.type().name();
        String days = rule == null || rule.daysOfWeek() == null ? null
                : rule.daysOfWeek().stream().map(Enum::name)
                .distinct().collect(Collectors.joining(","));
        Integer interval = rule == null ? null : rule.intervalDays();
        java.sql.Date until = rule == null || rule.until() == null ? null
                : java.sql.Date.valueOf(rule.until());
        if (create) {
            jdbc.update("""
                    INSERT INTO events
                    (id, circle_id, created_by, title, kind, description, start_at, end_at,
                     recurrence_type, recurrence_days, recurrence_interval, recurrence_until, location)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, id, circleId, creator, request.title(), request.kind().name(),
                    request.description(), Timestamp.from(request.startAt()),
                    Timestamp.from(request.endAt()), type, days, interval, until, request.location());
        } else {
            jdbc.update("""
                    UPDATE events SET title = ?, kind = ?, description = ?, start_at = ?, end_at = ?,
                        recurrence_type = ?, recurrence_days = ?, recurrence_interval = ?,
                        recurrence_until = ?, location = ?
                    WHERE id = ? AND circle_id = ?
                    """, request.title(), request.kind().name(), request.description(),
                    Timestamp.from(request.startAt()), Timestamp.from(request.endAt()),
                    type, days, interval, until, request.location(), id, circleId);
        }
    }

    private void replaceParticipants(UUID id, List<UUID> participants) {
        jdbc.update("DELETE FROM event_participants WHERE event_id = ?", id);
        if (participants != null) {
            for (UUID participant : participants) {
                jdbc.update(
                        "INSERT INTO event_participants (event_id, user_id) VALUES (?, ?)",
                        id, participant
                );
            }
        }
    }

    private CalendarEventResponse loadLocked(UUID circleId, UUID id) {
        List<CalendarEventResponse> events = jdbc.query("""
                SELECT * FROM events WHERE id = ? AND circle_id = ? FOR UPDATE
                """, (rs, rowNum) -> map(rs), id, circleId);
        if (events.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Событие не найдено");
        }
        return withParticipants(events.get(0));
    }

    CalendarEventResponse load(UUID circleId, UUID id) {
        List<CalendarEventResponse> events = jdbc.query("""
                SELECT * FROM events WHERE id = ? AND circle_id = ?
                """, (rs, rowNum) -> map(rs), id, circleId);
        if (events.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Событие не найдено");
        }
        return withParticipants(events.get(0));
    }

    private List<CalendarEventResponse> readEvents(UUID circleId, Instant from, Instant to) {
        List<CalendarEventResponse> events = jdbc.query("""
                SELECT * FROM events
                WHERE circle_id = ? AND start_at < ?
                  AND (recurrence_type IS NOT NULL OR end_at >= ?)
                ORDER BY start_at, id
                """, (rs, rowNum) -> map(rs), circleId, Timestamp.from(to), Timestamp.from(from));
        return events.stream().map(this::withParticipants).toList();
    }

    private CalendarEventResponse withParticipants(CalendarEventResponse event) {
        List<UUID> participants = jdbc.query("""
                SELECT user_id FROM event_participants WHERE event_id = ? ORDER BY user_id
                """, (rs, i) -> rs.getObject("user_id", UUID.class), event.id());
        return new CalendarEventResponse(
                event.id(), event.circleId(), event.createdBy(), event.title(),
                event.kind(), event.description(), event.startAt(), event.endAt(),
                event.recurrence(), participants, event.location(), event.createdAt()
        );
    }

    private CalendarEventResponse map(java.sql.ResultSet rs) throws java.sql.SQLException {
        String type = rs.getString("recurrence_type");
        CalendarEventRequest.Recurrence rule = null;
        if (type != null) {
            String days = rs.getString("recurrence_days");
            List<java.time.DayOfWeek> weekdays = days == null || days.isBlank()
                    ? List.of()
                    : java.util.Arrays.stream(days.split(","))
                    .map(java.time.DayOfWeek::valueOf).toList();
            rule = new CalendarEventRequest.Recurrence(
                    CalendarEventRequest.Recurrence.Type.valueOf(type),
                    weekdays,
                    (Integer) rs.getObject("recurrence_interval"),
                    rs.getDate("recurrence_until") == null
                            ? null : rs.getDate("recurrence_until").toLocalDate()
            );
        }
        return new CalendarEventResponse(
                rs.getObject("id", UUID.class),
                rs.getObject("circle_id", UUID.class),
                rs.getObject("created_by", UUID.class),
                rs.getString("title"),
                CalendarEventRequest.Kind.valueOf(rs.getString("kind")),
                rs.getString("description"),
                rs.getTimestamp("start_at").toInstant(),
                rs.getTimestamp("end_at").toInstant(),
                rule, List.of(),
                rs.getString("location"),
                rs.getTimestamp("created_at").toInstant()
        );
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private record Actor(UUID userId, CircleRole role) {
    }
}
