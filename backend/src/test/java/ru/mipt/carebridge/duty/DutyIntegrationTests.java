package ru.mipt.carebridge.duty;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DutyIntegrationTests {
    private DutyRepository duties;
    private CircleMemberRepository members;
    private UserRepository users;
    private CircleRepository circles;
    private PermissionMatrix permissions;
    private DutyResolver resolver;
    private DutyService service;
    private UUID circle;
    private UUID caregiver;
    private UUID another;

    @BeforeEach
    void setup() {
        duties = mock(DutyRepository.class);
        members = mock(CircleMemberRepository.class);
        users = mock(UserRepository.class);
        circles = mock(CircleRepository.class);
        permissions = mock(PermissionMatrix.class);
        circle = UUID.randomUUID();
        caregiver = UUID.randomUUID();
        another = UUID.randomUUID();
        User actor = user(caregiver);
        when(users.findByEmail("actor@test.example")).thenReturn(Optional.of(actor));
        when(users.getReferenceById(any(UUID.class))).thenAnswer(inv -> user(inv.getArgument(0)));
        when(permissions.require(eq(circle), eq(caregiver), eq(PermissionMatrix.Section.CIRCLE),
                eq(PermissionMatrix.Action.READ))).thenReturn(CircleRole.CAREGIVER);
        when(members.findByCircleIdAndUserId(eq(circle), any(UUID.class))).thenAnswer(inv -> {
            CircleMember member = new CircleMember();
            member.setCircleId(circle);
            member.setUserId(inv.getArgument(1));
            member.setRole(CircleRole.CAREGIVER);
            return Optional.of(member);
        });
        when(duties.saveAndFlush(any(Duty.class))).thenAnswer(inv -> inv.getArgument(0));
        resolver = new DutyResolver(duties, circles);
        service = new DutyService(duties, members, users, permissions, resolver, circles);
    }

    private User user(UUID id) {
        User user = new User();
        user.setId(id);
        user.setName("User");
        return user;
    }

    private DutyRequest request(UUID id) {
        return new DutyRequest(id, List.of(1, 2), LocalDate.of(2026, 11, 1), null, "09:00", "18:00", null);
    }

    private Duty stored(UUID id, UUID userId) {
        Duty duty = new Duty();
        duty.setId(id);
        duty.setCircleId(circle);
        duty.setUser(user(userId));
        duty.setCreatedBy(caregiver);
        duty.setStartTime(LocalTime.of(9, 0));
        duty.setEndTime(LocalTime.of(18, 0));
        duty.setDaysOfWeek("1,2,");
        duty.setValidFrom(LocalDate.of(2026, 11, 1));
        return duty;
    }

    @Test
    void caregiverCanCreateOnlyOwnDuty() {
        when(duties.findForCircle(eq(circle), any(UUID.class))).thenAnswer(inv ->
                Optional.of(stored(inv.getArgument(1), caregiver)));
        DutyResponse created = service.create(circle, "actor@test.example", request(caregiver));
        assertEquals(caregiver, created.member().getId());
        assertEquals(List.of(1, 2), created.daysOfWeek());
        assertEquals("09:00", created.startTime());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.create(circle, "actor@test.example", request(another))).getStatusCode().value());
        verify(duties, times(1)).saveAndFlush(any(Duty.class));
    }

    @Test
    void caregiverCannotEditAnotherPersonsDuty() {
        UUID dutyId = UUID.randomUUID();
        when(duties.lockForCircle(circle, dutyId)).thenReturn(Optional.of(stored(dutyId, another)));
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.update(circle, dutyId, "actor@test.example", request(caregiver)))
                .getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.delete(circle, dutyId, "actor@test.example")).getStatusCode().value());
        verify(duties, never()).delete(any());
    }

    @Test
    void recipientHasReadOnlyAccess() {
        when(permissions.require(eq(circle), eq(caregiver), eq(PermissionMatrix.Section.CIRCLE),
                eq(PermissionMatrix.Action.READ))).thenReturn(CircleRole.RECIPIENT);
        assertTrue(service.list(circle, "actor@test.example").isEmpty());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> service.create(circle, "actor@test.example", request(caregiver)))
                .getStatusCode().value());
    }

    @Test
    void currentDutyUsesLocalTimeAndWeekdays() {
        Circle currentCircle = new Circle();
        currentCircle.setId(circle);
        currentCircle.setTimeZone("Europe/Amsterdam");
        when(circles.findById(circle)).thenReturn(Optional.of(currentCircle));
        when(duties.candidates(eq(circle), any(LocalDate.class)))
                .thenReturn(List.of(stored(UUID.randomUUID(), caregiver)));
        assertEquals(1, resolver.active(circle, Instant.parse("2026-11-02T08:30:00Z")).size());
        assertEquals(0, resolver.active(circle, Instant.parse("2026-11-02T07:30:00Z")).size());
        assertEquals(0, resolver.active(circle, Instant.parse("2026-11-04T08:30:00Z")).size());
    }

    @Test
    void shiftsAreExpandedByDayInRecipientTimeZone() {
        Circle currentCircle = new Circle();
        currentCircle.setId(circle);
        currentCircle.setTimeZone("Europe/Moscow");
        when(circles.findById(circle)).thenReturn(Optional.of(currentCircle));
        // пн и вт 09:00–18:00 с 1 ноября 2026; неделя 2–8 ноября
        when(duties.findForCircle(circle)).thenReturn(List.of(stored(UUID.randomUUID(), caregiver)));

        List<DutyShiftResponse> shifts = service.shifts(circle, "actor@test.example",
                LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8));

        assertEquals(2, shifts.size());
        assertEquals(LocalDate.of(2026, 11, 2), shifts.get(0).date());
        assertEquals(Instant.parse("2026-11-02T06:00:00Z"), shifts.get(0).startsAt());
        assertEquals("09:00", shifts.get(0).localStart());
        assertEquals("18:00", shifts.get(0).localEnd());
        assertEquals(LocalDate.of(2026, 11, 3), shifts.get(1).date());
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> service.shifts(circle,
                "actor@test.example", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31)))
                .getStatusCode().value());
    }

    @Test
    void foreignCircleIsRejectedBeforeDutyLookup() {
        UUID foreign = UUID.randomUUID();
        when(permissions.require(eq(foreign), eq(caregiver), eq(PermissionMatrix.Section.CIRCLE),
                eq(PermissionMatrix.Action.READ))).thenThrow(new CircleNotFoundException());
        assertThrows(CircleNotFoundException.class, () -> service.list(foreign, "actor@test.example"));
        verifyNoInteractions(duties);
    }
}
