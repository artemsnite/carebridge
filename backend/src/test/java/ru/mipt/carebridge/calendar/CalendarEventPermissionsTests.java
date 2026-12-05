package ru.mipt.carebridge.calendar;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CalendarEventPermissionsTests {
    private JdbcTemplate jdbc;
    private UserRepository users;
    private PermissionMatrix permissions;
    private CalendarEventService service;
    private final UUID circleId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID authorId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        users = mock(UserRepository.class);
        permissions = mock(PermissionMatrix.class);
        User user = new User();
        user.setId(userId);
        when(users.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        service = new CalendarEventService(jdbc, users, mock(CircleRepository.class), permissions);
    }

    @Test
    void recipientCannotCreate() {
        role(CircleRole.RECIPIENT);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.create(circleId, "test@example.com", request()));
        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(jdbc);
    }

    @Test
    void caregiverCannotEditOthersEvent() {
        role(CircleRole.CAREGIVER);
        storedEvent(authorId);
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.update(circleId, eventId, "test@example.com", request()));
        assertEquals(403, error.getStatusCode().value());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void caregiverCanDeleteOwnEvent() {
        role(CircleRole.CAREGIVER);
        storedEvent(userId);
        service.delete(circleId, eventId, "test@example.com");
        verify(jdbc).update("DELETE FROM events WHERE id = ? AND circle_id = ?", eventId, circleId);
    }

    @Test
    void otherCircleIsNotVisible() {
        when(permissions.require(eq(circleId), eq(userId),
                eq(PermissionMatrix.Section.CIRCLE), eq(PermissionMatrix.Action.READ)))
                .thenThrow(new CircleNotFoundException());
        assertThrows(CircleNotFoundException.class,
                () -> service.get(circleId, eventId, "test@example.com"));
        verifyNoInteractions(jdbc);
    }

    @SuppressWarnings("unchecked")
    private void storedEvent(UUID author) {
        CalendarEventResponse event = new CalendarEventResponse(
                eventId, circleId, author, "Визит",
                CalendarEventRequest.Kind.VISIT,
                null, Instant.parse("2026-04-01T09:00:00Z"),
                Instant.parse("2026-04-01T10:00:00Z"),
                null, List.of(), null, Instant.parse("2026-03-30T09:00:00Z")
        );
        doReturn(List.of(event)).when(jdbc).query(
                anyString(), any(RowMapper.class), eq(eventId), eq(circleId)
        );
    }

    private void role(CircleRole role) {
        when(permissions.require(eq(circleId), eq(userId),
                eq(PermissionMatrix.Section.CIRCLE), eq(PermissionMatrix.Action.READ)))
                .thenReturn(role);
    }

    private CalendarEventRequest request() {
        return new CalendarEventRequest(
                "Визит", CalendarEventRequest.Kind.VISIT,
                null, Instant.parse("2026-04-01T09:00:00Z"),
                Instant.parse("2026-04-01T10:00:00Z"),
                null, List.of(), null
        );
    }
}
