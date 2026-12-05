package ru.mipt.carebridge.calendar;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Перевод между контрактом (день + «ЧЧ:ММ» в поясе подопечного) и внутренней моделью
 * календаря (моменты в UTC, как их хранят база и напоминания).
 */
@Component
public class CalendarEventMapper {
    private final UserRepository users;

    public CalendarEventMapper(UserRepository users) {
        this.users = users;
    }

    public CalendarEventRequest toInternal(EventRequest request, ZoneId zone) {
        LocalTime startTime = CalendarTimes.parse(request.startTime());
        LocalTime endTime = CalendarTimes.parse(request.endTime());
        if (endTime != null && endTime.isBefore(startTime)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Окончание раньше начала");
        }
        Instant start = request.date().atTime(startTime).atZone(zone).toInstant();
        // без времени окончания — событие без длительности
        Instant end = endTime == null ? start : request.date().atTime(endTime).atZone(zone).toInstant();
        return new CalendarEventRequest(
                request.title(), request.kind(), request.note(), start, end,
                toInternal(request.recurrence()), request.participantIds(), request.location()
        );
    }

    private CalendarEventRequest.Recurrence toInternal(RecurrenceDto rule) {
        if (rule == null) {
            return null;
        }
        return switch (rule.kind()) {
            case WEEKLY -> {
                if (rule.daysOfWeek() == null || rule.daysOfWeek().isEmpty()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Укажите дни недели");
                }
                yield new CalendarEventRequest.Recurrence(CalendarEventRequest.Recurrence.Type.WEEKLY,
                        rule.daysOfWeek().stream().map(DayOfWeek::of).distinct().toList(), null, rule.until());
            }
            case EVERY_N_DAYS -> {
                if (rule.intervalDays() == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Укажите, через сколько дней повторять");
                }
                yield new CalendarEventRequest.Recurrence(CalendarEventRequest.Recurrence.Type.INTERVAL,
                        null, rule.intervalDays(), rule.until());
            }
        };
    }

    public EventResponse toResponse(CalendarEventResponse event, ZoneId zone) {
        Map<UUID, String> names = names(people(List.of(event)));
        return new EventResponse(
                event.id(), event.kind(), event.title(),
                event.startAt().atZone(zone).toLocalDate(),
                CalendarTimes.local(event.startAt(), zone),
                event.endAt().equals(event.startAt()) ? null : CalendarTimes.local(event.endAt(), zone),
                event.location(), event.description(),
                refs(event.participantIds(), names), toContract(event.recurrence()),
                ref(event.createdBy(), names), event.createdAt()
        );
    }

    public List<EventOccurrenceResponse> toOccurrences(List<CalendarOccurrence> occurrences, ZoneId zone) {
        Set<UUID> ids = new HashSet<>();
        for (CalendarOccurrence occurrence : occurrences) {
            ids.add(occurrence.createdBy());
            ids.addAll(occurrence.participantIds());
        }
        Map<UUID, String> names = names(ids);
        return occurrences.stream().map(occurrence -> {
            boolean instant = occurrence.endAt().equals(occurrence.startAt());
            return new EventOccurrenceResponse(
                    occurrence.id(), occurrence.kind(), occurrence.title(),
                    occurrence.startAt().atZone(zone).toLocalDate(),
                    occurrence.startAt(), instant ? null : occurrence.endAt(),
                    CalendarTimes.local(occurrence.startAt(), zone),
                    instant ? null : CalendarTimes.local(occurrence.endAt(), zone),
                    occurrence.location(), occurrence.description(),
                    refs(occurrence.participantIds(), names), occurrence.recurring(),
                    ref(occurrence.createdBy(), names)
            );
        }).toList();
    }

    private RecurrenceDto toContract(CalendarEventRequest.Recurrence rule) {
        if (rule == null) {
            return null;
        }
        return switch (rule.type()) {
            case WEEKLY -> new RecurrenceDto(RecurrenceDto.Kind.WEEKLY,
                    rule.daysOfWeek().stream().map(DayOfWeek::getValue).sorted().toList(), null, rule.until());
            case INTERVAL -> new RecurrenceDto(RecurrenceDto.Kind.EVERY_N_DAYS, null,
                    rule.intervalDays(), rule.until());
        };
    }

    private Set<UUID> people(List<CalendarEventResponse> events) {
        Set<UUID> ids = new HashSet<>();
        for (CalendarEventResponse event : events) {
            ids.add(event.createdBy());
            ids.addAll(event.participantIds());
        }
        return ids;
    }

    private Map<UUID, String> names(Collection<UUID> ids) {
        return users.findAllById(ids).stream().collect(Collectors.toMap(User::getId, User::getName));
    }

    private List<UserRef> refs(List<UUID> ids, Map<UUID, String> names) {
        return ids.stream().map(id -> ref(id, names)).toList();
    }

    private UserRef ref(UUID id, Map<UUID, String> names) {
        return new UserRef(id, names.getOrDefault(id, ""));
    }
}
