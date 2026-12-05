package ru.mipt.carebridge.duty;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.calendar.CalendarTimes;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DutyService {
    private final DutyRepository duties;
    private final CircleMemberRepository members;
    private final UserRepository users;
    private final PermissionMatrix permissions;
    private final DutyResolver resolver;
    private final CircleRepository circles;

    public DutyService(DutyRepository duties, CircleMemberRepository members, UserRepository users,
                       PermissionMatrix permissions, DutyResolver resolver, CircleRepository circles) {
        this.duties = duties;
        this.members = members;
        this.users = users;
        this.permissions = permissions;
        this.resolver = resolver;
        this.circles = circles;
    }

    public List<DutyResponse> list(UUID circleId, String email) {
        access(circleId, email);
        return duties.findForCircle(circleId).stream().map(this::map).toList();
    }

    public DutyResponse get(UUID circleId, UUID dutyId, String email) {
        access(circleId, email);
        return map(load(circleId, dutyId, false));
    }

    /** Дежурства за дни from…to включительно, по дням и по времени */
    public List<DutyShiftResponse> shifts(UUID circleId, String email, LocalDate from, LocalDate to) {
        access(circleId, email);
        ZoneId zone = ZoneId.of(circles.findById(circleId).orElseThrow(CircleNotFoundException::new).getTimeZone());
        CalendarTimes.period(from, to, zone);
        List<DutyShiftResponse> result = new ArrayList<>();
        for (Duty duty : duties.findForCircle(circleId)) {
            Set<DayOfWeek> weekdays = weekdays(duty);
            LocalDate first = duty.getValidFrom().isAfter(from) ? duty.getValidFrom() : from;
            LocalDate last = duty.getValidUntil() != null && duty.getValidUntil().isBefore(to)
                    ? duty.getValidUntil() : to;
            for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
                if (!weekdays.contains(day.getDayOfWeek())) {
                    continue;
                }
                Instant start = day.atTime(duty.getStartTime()).atZone(zone).toInstant();
                Instant end = day.atTime(duty.getEndTime()).atZone(zone).toInstant();
                result.add(new DutyShiftResponse(duty.getId(), member(duty), day, start, end,
                        CalendarTimes.format(duty.getStartTime()), CalendarTimes.format(duty.getEndTime())));
            }
        }
        result.sort(Comparator.comparing(DutyShiftResponse::startsAt).thenComparing(DutyShiftResponse::dutyId));
        return result;
    }

    public List<CurrentDutyResponse> current(UUID circleId, String email, Instant at) {
        access(circleId, email);
        return resolver.active(circleId, at == null ? Instant.now() : at).stream()
                .map(d -> new CurrentDutyResponse(d.id(), d.userId(), d.userName(), d.until())).toList();
    }

    @Transactional
    public DutyResponse create(UUID circleId, String email, DutyRequest request) {
        Actor actor = access(circleId, email);
        validate(circleId, actor, request);
        Duty duty = new Duty();
        duty.setId(UUID.randomUUID());
        duty.setCircleId(circleId);
        duty.setCreatedBy(actor.id());
        assign(duty, request);
        duties.saveAndFlush(duty);
        return map(load(circleId, duty.getId(), false));
    }

    @Transactional
    public DutyResponse update(UUID circleId, UUID dutyId, String email, DutyRequest request) {
        Actor actor = access(circleId, email);
        Duty duty = load(circleId, dutyId, true);
        canEdit(actor, duty);
        validate(circleId, actor, request);
        assign(duty, request);
        duties.flush();
        return map(load(circleId, dutyId, false));
    }

    @Transactional
    public void delete(UUID circleId, UUID dutyId, String email) {
        Actor actor = access(circleId, email);
        Duty duty = load(circleId, dutyId, true);
        canEdit(actor, duty);
        duties.delete(duty);
    }

    private Actor access(UUID circleId, String email) {
        UUID actorId = users.findByEmail(email).orElseThrow(UserNotFoundException::new).getId();
        CircleRole role = permissions.require(circleId, actorId,
                PermissionMatrix.Section.CIRCLE, PermissionMatrix.Action.READ);
        return new Actor(actorId, role);
    }

    private void validate(UUID circleId, Actor actor, DutyRequest request) {
        if (actor.role() == CircleRole.RECIPIENT) {
            throw forbidden();
        }
        // сиделка ставит дежурство только себе
        if (actor.role() == CircleRole.CAREGIVER && !actor.id().equals(request.memberId())) {
            throw forbidden();
        }
        LocalTime start = CalendarTimes.parse(request.startTime());
        LocalTime end = CalendarTimes.parse(request.endTime());
        // ночные дежурства через полночь — P1
        if (!start.isBefore(end)
                || request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректное расписание дежурства");
        }
        var member = members.findByCircleIdAndUserId(circleId, request.memberId());
        if (member.isEmpty() || member.get().getRole() == CircleRole.RECIPIENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Дежурный должен быть участником круга");
        }
    }

    private void canEdit(Actor actor, Duty duty) {
        if (actor.role() == CircleRole.RECIPIENT || actor.role() == CircleRole.CAREGIVER
                && !actor.id().equals(duty.getUserId())) {
            throw forbidden();
        }
    }

    private ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Нет прав на дежурство");
    }

    private Duty load(UUID circleId, UUID id, boolean lock) {
        return (lock ? duties.lockForCircle(circleId, id) : duties.findForCircle(circleId, id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Дежурство не найдено"));
    }

    private void assign(Duty duty, DutyRequest request) {
        duty.setUser(users.getReferenceById(request.memberId()));
        duty.setStartTime(CalendarTimes.parse(request.startTime()));
        duty.setEndTime(CalendarTimes.parse(request.endTime()));
        // дни не указаны — каждый день
        List<Integer> days = request.daysOfWeek() == null || request.daysOfWeek().isEmpty()
                ? List.of(1, 2, 3, 4, 5, 6, 7) : request.daysOfWeek();
        duty.setDaysOfWeek(days.stream().distinct().sorted()
                .map(day -> Integer.toString(day)).collect(Collectors.joining(",", "", ",")));
        duty.setValidFrom(request.startDate());
        duty.setValidUntil(request.endDate());
        duty.setNote(request.note());
    }

    private DutyResponse map(Duty duty) {
        return new DutyResponse(duty.getId(), member(duty),
                weekdays(duty).stream().map(DayOfWeek::getValue).toList(),
                duty.getValidFrom(), duty.getValidUntil(),
                CalendarTimes.format(duty.getStartTime()), CalendarTimes.format(duty.getEndTime()),
                duty.getNote());
    }

    private UserRef member(Duty duty) {
        return new UserRef(duty.getUserId(), duty.getUser().getName());
    }

    private Set<DayOfWeek> weekdays(Duty duty) {
        return Arrays.stream(duty.getDaysOfWeek().split(","))
                .filter(s -> !s.isBlank()).map(s -> DayOfWeek.of(Integer.parseInt(s)))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DayOfWeek.class)));
    }

    private record Actor(UUID id, CircleRole role) { }
}
