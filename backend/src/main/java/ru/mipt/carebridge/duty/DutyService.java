package ru.mipt.carebridge.duty;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;
import java.time.DayOfWeek;
import java.time.Instant;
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

    public DutyService(DutyRepository duties, CircleMemberRepository members, UserRepository users,
                       PermissionMatrix permissions, DutyResolver resolver) {
        this.duties = duties;
        this.members = members;
        this.users = users;
        this.permissions = permissions;
        this.resolver = resolver;
    }

    public List<DutyResponse> list(UUID circleId, String email) {
        access(circleId, email);
        return duties.findForCircle(circleId).stream().map(this::map).toList();
    }

    public DutyResponse get(UUID circleId, UUID dutyId, String email) {
        access(circleId, email);
        return map(load(circleId, dutyId, false));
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
        if (actor.role() == CircleRole.CAREGIVER && !actor.id().equals(request.userId())) {
            throw forbidden();
        }
        if (request.startTime() == null || request.endTime() == null
                || !request.startTime().isBefore(request.endTime())
                || request.validFrom() == null || request.daysOfWeek() == null
                || request.daysOfWeek().isEmpty()
                || request.validUntil() != null && request.validUntil().isBefore(request.validFrom())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректное расписание дежурства");
        }
        var member = members.findByCircleIdAndUserId(circleId, request.userId());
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
        duty.setUser(users.getReferenceById(request.userId()));
        duty.setStartTime(request.startTime());
        duty.setEndTime(request.endTime());
        duty.setDaysOfWeek(request.daysOfWeek().stream().sorted(Comparator.naturalOrder())
                .map(day -> Integer.toString(day.getValue())).collect(Collectors.joining(",", "", ",")));
        duty.setValidFrom(request.validFrom());
        duty.setValidUntil(request.validUntil());
    }

    private DutyResponse map(Duty duty) {
        Set<DayOfWeek> weekdays = Arrays.stream(duty.getDaysOfWeek().split(","))
                .filter(s -> !s.isBlank()).map(s -> DayOfWeek.of(Integer.parseInt(s)))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DayOfWeek.class)));
        return new DutyResponse(duty.getId(), duty.getCircleId(), duty.getUserId(), duty.getUser().getName(),
                duty.getCreatedBy(), duty.getStartTime(), duty.getEndTime(), weekdays,
                duty.getValidFrom(), duty.getValidUntil());
    }

    private record Actor(UUID id, CircleRole role) { }
}
