
package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import ru.mipt.carebridge.dto.SosAlertResponse;
import ru.mipt.carebridge.entity.DiaryEntry;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.SosAlert;
import ru.mipt.carebridge.entity.SosResponse;
import ru.mipt.carebridge.entity.SosResponseKind;
import ru.mipt.carebridge.entity.SosStatus;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.SosStateConflictException;
import ru.mipt.carebridge.repository.DiaryEntryRepository;
import ru.mipt.carebridge.repository.SosAlertRepository;
import ru.mipt.carebridge.repository.SosResponseRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;
import ru.mipt.carebridge.service.SosAlertService;
import ru.mipt.carebridge.service.SosDispatchService;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SosAlertServiceTests {

    @Mock
    private SosAlertRepository sosAlertRepository;

    @Mock
    private PermissionMatrix permissionMatrix;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SosResponseRepository sosResponseRepository;

    @Mock
    private SosDispatchService sosDispatchService;

    @Mock
    private DiaryEntryRepository diaryEntryRepository;

    @InjectMocks
    private SosAlertService sosAlertService;

    private final UUID circleId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID idempotencyKey = UUID.randomUUID();
    private final String email = "user@example.com";

    private User user;

    @BeforeEach
    void setUp() {
        user = mock(User.class);

        when(user.getId()).thenReturn(userId);
        lenient().when(user.getName()).thenReturn("Test User");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        lenient().when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        lenient().when(permissionMatrix.require(
                eq(circleId),
                eq(userId),
                any(PermissionMatrix.Section.class),
                any(PermissionMatrix.Action.class)
        )).thenReturn(CircleRole.OWNER);
    }

    @Test
    void createStoresActiveAlert() {
        when(sosAlertRepository.findByCircleIdAndIdempotencyKey(
                circleId, idempotencyKey
        )).thenReturn(Optional.empty());

        when(sosAlertRepository.save(any(SosAlert.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SosAlertResponse response = sosAlertService.create(
                circleId, idempotencyKey, null, email
        );

        assertNotNull(response);

        ArgumentCaptor<SosAlert> captor =
                ArgumentCaptor.forClass(SosAlert.class);

        verify(sosAlertRepository).save(captor.capture());

        SosAlert savedAlert = captor.getValue();

        assertNotNull(savedAlert.getId());
        assertEquals(circleId, savedAlert.getCircleId());
        assertEquals(userId, savedAlert.getCreatedBy());
        assertEquals(idempotencyKey, savedAlert.getIdempotencyKey());
        assertEquals(SosStatus.ACTIVE, savedAlert.getStatus());
        assertNotNull(savedAlert.getCreatedAt());
        verify(sosDispatchService).sendInitial(savedAlert);
    }

    @Test
    void repeatedIdempotencyKeyReturnsExistingAlertWithoutSavingAgain() {
        SosAlert existingAlert = new SosAlert();
        existingAlert.setId(UUID.randomUUID());
        existingAlert.setCircleId(circleId);
        existingAlert.setCreatedBy(userId);
        existingAlert.setIdempotencyKey(idempotencyKey);
        existingAlert.setStatus(SosStatus.ACTIVE);
        existingAlert.setCreatedAt(Instant.now());
        existingAlert.setComment("Need help");

        when(sosAlertRepository.findByCircleIdAndIdempotencyKey(
                circleId, idempotencyKey
        )).thenReturn(Optional.of(existingAlert));

        SosAlertResponse response = sosAlertService.create(
                circleId, idempotencyKey, null, email
        );

        assertNotNull(response);

        verify(sosAlertRepository, never()).save(any(SosAlert.class));
        verifyNoInteractions(sosDispatchService);
    }

    @Test
    void cancelChangesActiveAlertToCancelled() {
        SosAlert alert = new SosAlert();
        alert.setId(UUID.randomUUID());
        alert.setCircleId(circleId);
        alert.setCreatedBy(userId);
        alert.setIdempotencyKey(idempotencyKey);
        alert.setStatus(SosStatus.ACTIVE);
        alert.setCreatedAt(Instant.now());

        when(sosAlertRepository.findByIdAndCircleId(
                alert.getId(), circleId
        )).thenReturn(Optional.of(alert));

        when(sosAlertRepository.save(any(SosAlert.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SosAlertResponse response = sosAlertService.cancel(
                circleId, alert.getId(), email
        );

        assertNotNull(response);
        assertEquals(SosStatus.CANCELLED, alert.getStatus());
        assertNotNull(alert.getCancelledAt());
        assertEquals(userId, alert.getCancelledBy());

        verify(sosAlertRepository).save(alert);
    }

    @Test
    void resolveChangesActiveAlertToResolved() {
        SosAlert alert = new SosAlert();
        alert.setId(UUID.randomUUID());
        alert.setCircleId(circleId);
        alert.setCreatedBy(userId);
        alert.setIdempotencyKey(idempotencyKey);
        alert.setStatus(SosStatus.ACTIVE);
        alert.setCreatedAt(Instant.now());

        when(sosAlertRepository.findByIdAndCircleId(
                alert.getId(), circleId
        )).thenReturn(Optional.of(alert));

        when(sosAlertRepository.save(any(SosAlert.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SosAlertResponse response = sosAlertService.resolve(
                circleId, alert.getId(), "Помощь больше не нужна", email
        );

        assertNotNull(response);
        assertEquals(SosStatus.RESOLVED, alert.getStatus());
        assertEquals("Помощь больше не нужна", alert.getResolutionComment());
        assertNotNull(alert.getResolvedAt());
        assertEquals(userId, alert.getResolvedBy());

        verify(sosAlertRepository).save(alert);
        ArgumentCaptor<DiaryEntry> entry = ArgumentCaptor.forClass(DiaryEntry.class);
        verify(diaryEntryRepository).save(entry.capture());
        assertEquals(alert.getId(), entry.getValue().getSosAlertId());
        assertEquals(circleId, entry.getValue().getCircleId());
        assertEquals(user, entry.getValue().getAuthor());
        assertEquals(alert.getResolvedAt(), entry.getValue().getCreatedAt());
        assertEquals("Тревога закрыта: Помощь больше не нужна", entry.getValue().getText());
    }

    @Test
    void cancelAlreadyResolvedAlertThrowsConflict() {
        SosAlert alert = new SosAlert();
        alert.setId(UUID.randomUUID());
        alert.setCircleId(circleId);
        alert.setCreatedBy(userId);
        alert.setIdempotencyKey(idempotencyKey);
        alert.setStatus(SosStatus.RESOLVED);
        alert.setCreatedAt(Instant.now());

        when(sosAlertRepository.findByIdAndCircleId(
                alert.getId(), circleId
        )).thenReturn(Optional.of(alert));

        assertThrows(
                SosStateConflictException.class,
                () -> sosAlertService.cancel(circleId, alert.getId(), email)
        );

        verify(sosAlertRepository, never()).save(any(SosAlert.class));
    }

    @Test
    void resolveAlreadyCancelledAlertThrowsConflict() {
        SosAlert alert = new SosAlert();
        alert.setId(UUID.randomUUID());
        alert.setCircleId(circleId);
        alert.setCreatedBy(userId);
        alert.setIdempotencyKey(idempotencyKey);
        alert.setStatus(SosStatus.CANCELLED);
        alert.setCreatedAt(Instant.now());

        when(sosAlertRepository.findByIdAndCircleId(
                alert.getId(), circleId
        )).thenReturn(Optional.of(alert));

        assertThrows(
                SosStateConflictException.class,
                () -> sosAlertService.resolve(
                        circleId, alert.getId(), "Комментарий", email
                )
        );

        verify(sosAlertRepository, never()).save(any(SosAlert.class));
    }

    @Test
    void respondSavesNewResponse() {
        UUID alertId = UUID.randomUUID();

        SosAlert alert = new SosAlert();
        alert.setId(alertId);
        alert.setCircleId(circleId);
        alert.setStatus(SosStatus.ACTIVE);

        when(sosAlertRepository.findByIdAndCircleId(alertId, circleId))
                .thenReturn(Optional.of(alert));

        when(sosResponseRepository.findByAlertIdAndUserId(alertId, userId))
                .thenReturn(Optional.empty());

        when(sosResponseRepository.save(any(SosResponse.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SosAlertResponse result = sosAlertService.respond(
                circleId, alertId, SosResponseKind.GOING, email
        );

        assertNotNull(result);

        ArgumentCaptor<SosResponse> captor =
                ArgumentCaptor.forClass(SosResponse.class);

        verify(sosResponseRepository).save(captor.capture());

        SosResponse saved = captor.getValue();

        assertEquals(alertId, saved.getAlertId());
        assertEquals(userId, saved.getUserId());
        assertEquals(SosResponseKind.GOING, saved.getKind());
        assertNotNull(saved.getRespondedAt());
    }

    @Test
    void respondUpdatesExistingResponse() {
        UUID alertId = UUID.randomUUID();

        SosAlert alert = new SosAlert();
        alert.setId(alertId);
        alert.setCircleId(circleId);
        alert.setStatus(SosStatus.ACTIVE);

        Instant previousRespondedAt =
                Instant.parse("2025-01-01T10:00:00Z");

        SosResponse existing = new SosResponse();
        existing.setId(UUID.randomUUID());
        existing.setAlertId(alertId);
        existing.setUserId(userId);
        existing.setKind(SosResponseKind.GOING);
        existing.setRespondedAt(previousRespondedAt);

        when(sosAlertRepository.findByIdAndCircleId(alertId, circleId))
                .thenReturn(Optional.of(alert));

        when(sosResponseRepository.findByAlertIdAndUserId(alertId, userId))
                .thenReturn(Optional.of(existing));

        when(sosResponseRepository.save(any(SosResponse.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SosAlertResponse result = sosAlertService.respond(
                circleId, alertId, SosResponseKind.CALLING, email
        );

        assertNotNull(result);

        verify(sosResponseRepository).save(existing);
        assertEquals(SosResponseKind.CALLING, existing.getKind());
        assertNotNull(existing.getRespondedAt());
        assertFalse(existing.getRespondedAt().isBefore(previousRespondedAt));
    }

    @Test
    void respondToResolvedAlertThrowsConflict() {
        UUID alertId = UUID.randomUUID();

        SosAlert alert = new SosAlert();
        alert.setId(alertId);
        alert.setCircleId(circleId);
        alert.setStatus(SosStatus.RESOLVED);

        when(sosAlertRepository.findByIdAndCircleId(alertId, circleId))
                .thenReturn(Optional.of(alert));

        assertThrows(
                SosStateConflictException.class,
                () -> sosAlertService.respond(
                        circleId, alertId, SosResponseKind.GOING, email
                )
        );

        verify(sosResponseRepository, never()).save(any(SosResponse.class));
    }

    @Test
    void recipientCannotRespondToAlert() {
        UUID alertId = UUID.randomUUID();

        when(permissionMatrix.require(
                eq(circleId),
                eq(userId),
                eq(PermissionMatrix.Section.SOS),
                eq(PermissionMatrix.Action.RESOLVE)
        )).thenThrow(new AccessDeniedException("Недостаточно прав"));

        assertThrows(
                AccessDeniedException.class,
                () -> sosAlertService.respond(
                        circleId, alertId, SosResponseKind.GOING, email
                )
        );

        verify(sosAlertRepository, never())
                .findByIdAndCircleId(any(UUID.class), any(UUID.class));

        verify(sosResponseRepository, never())
                .save(any(SosResponse.class));
    }

    @Test
    void listReturnsResponsesForAlert() {
        UUID alertId = UUID.randomUUID();

        SosAlert alert = new SosAlert();
        alert.setId(alertId);
        alert.setCircleId(circleId);
        alert.setCreatedBy(userId);
        alert.setStatus(SosStatus.ACTIVE);
        alert.setCreatedAt(Instant.now());

        SosResponse savedResponse = new SosResponse();
        savedResponse.setId(UUID.randomUUID());
        savedResponse.setAlertId(alertId);
        savedResponse.setUserId(userId);
        savedResponse.setKind(SosResponseKind.GOING);
        savedResponse.setRespondedAt(Instant.now());

        when(sosAlertRepository.findAllByCircleIdOrderByCreatedAtDesc(circleId))
                .thenReturn(List.of(alert));

        when(sosResponseRepository.findAllByAlertId(alertId))
                .thenReturn(List.of(savedResponse));

        List<SosAlertResponse> result =
                sosAlertService.list(circleId, null, email);

        assertEquals(1, result.size());
        assertNotNull(result.get(0).getResponses());
        assertEquals(1, result.get(0).getResponses().size());

        assertEquals(
                SosResponseKind.GOING,
                result.get(0).getResponses().get(0).getKind()
        );

        assertNotNull(
                result.get(0).getResponses().get(0).getRespondedAt()
        );
    }

    @Test
    void recipientCannotResolveAlert() {
        UUID alertId = UUID.randomUUID();

        when(permissionMatrix.require(
                eq(circleId),
                eq(userId),
                eq(PermissionMatrix.Section.SOS),
                eq(PermissionMatrix.Action.RESOLVE)
        )).thenThrow(new AccessDeniedException("Недостаточно прав"));

        assertThrows(
                AccessDeniedException.class,
                () -> sosAlertService.resolve(
                        circleId, alertId, "Комментарий", email
                )
        );

        verify(sosAlertRepository, never()).save(any(SosAlert.class));
    }

    @Test
    void relativeCanResolveAlert() {
        UUID alertId = UUID.randomUUID();

        SosAlert alert = new SosAlert();
        alert.setId(alertId);
        alert.setCircleId(circleId);
        alert.setCreatedBy(userId);
        alert.setStatus(SosStatus.ACTIVE);
        alert.setCreatedAt(Instant.now());

        when(permissionMatrix.require(
                eq(circleId),
                eq(userId),
                eq(PermissionMatrix.Section.SOS),
                eq(PermissionMatrix.Action.RESOLVE)
        )).thenReturn(CircleRole.RELATIVE);

        when(sosAlertRepository.findByIdAndCircleId(alertId, circleId))
                .thenReturn(Optional.of(alert));

        when(sosAlertRepository.save(any(SosAlert.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SosAlertResponse result = sosAlertService.resolve(
                circleId, alertId, "Помощь больше не нужна", email
        );

        assertEquals(SosStatus.RESOLVED, alert.getStatus());
        assertEquals("Помощь больше не нужна", alert.getResolutionComment());
        assertEquals("Помощь больше не нужна", result.getResolutionComment());

        verify(sosAlertRepository).save(alert);
    }
}
