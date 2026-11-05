package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import ru.mipt.carebridge.dto.SosAlertResponse;
import ru.mipt.carebridge.entity.SosAlert;
import ru.mipt.carebridge.entity.SosStatus;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.SosAlertRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;
import ru.mipt.carebridge.service.SosAlertService;
import ru.mipt.carebridge.exception.SosStateConflictException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SosAlertServiceTests {

    @Mock
    private SosAlertRepository sosAlertRepository;

    @Mock
    private CircleMemberRepository circleMemberRepository;

    @Mock
    private PermissionMatrix permissionMatrix;

    @Mock
    private UserRepository userRepository;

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
        )).thenReturn(ru.mipt.carebridge.entity.CircleRole.OWNER);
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
                circleId, alert.getId(), email
        );

        assertNotNull(response);
        assertEquals(SosStatus.RESOLVED, alert.getStatus());
        assertNotNull(alert.getResolvedAt());
        assertEquals(userId, alert.getResolvedBy());

        verify(sosAlertRepository).save(alert);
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
                () -> sosAlertService.resolve(circleId, alert.getId(), email)
        );

        verify(sosAlertRepository, never()).save(any(SosAlert.class));
    }
}