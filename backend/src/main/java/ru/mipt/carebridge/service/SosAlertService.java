
package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.CreateSosAlertRequest;
import ru.mipt.carebridge.dto.SosAlertResponse;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.entity.SosAlert;
import ru.mipt.carebridge.entity.SosStatus;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.SosAlertNotFoundException;
import ru.mipt.carebridge.exception.SosStateConflictException;
import ru.mipt.carebridge.repository.SosAlertRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SosAlertService {

    private final SosAlertRepository sosAlertRepository;
    private final PermissionMatrix permissionMatrix;
    private final UserRepository userRepository;

    public SosAlertService(
            SosAlertRepository sosAlertRepository,
            PermissionMatrix permissionMatrix,
            UserRepository userRepository
    ) {
        this.sosAlertRepository = sosAlertRepository;
        this.permissionMatrix = permissionMatrix;
        this.userRepository = userRepository;
    }

    @Transactional
    public SosAlertResponse create(
            UUID circleId,
            UUID idempotencyKey,
            CreateSosAlertRequest request,
            String email
    ) {
        User user = getUser(email);
        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.SOS,
                PermissionMatrix.Action.CREATE
        );

        var existing = sosAlertRepository
                .findByCircleIdAndIdempotencyKey(circleId, idempotencyKey);

        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        SosAlert alert = new SosAlert();
        alert.setId(UUID.randomUUID());
        alert.setCircleId(circleId);
        alert.setCreatedBy(user.getId());
        alert.setIdempotencyKey(idempotencyKey);
        alert.setStatus(SosStatus.ACTIVE);
        alert.setComment(request == null ? null : request.getComment());
        alert.setCreatedAt(Instant.now());

        return toResponse(sosAlertRepository.save(alert));
    }

    @Transactional(readOnly = true)
    public List<SosAlertResponse> list(
            UUID circleId,
            SosStatus status,
            String email
    ) {
        User user = getUser(email);
        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.SOS,
                PermissionMatrix.Action.READ
        );

        List<SosAlert> alerts =
                sosAlertRepository.findAllByCircleIdOrderByCreatedAtDesc(circleId);

        return alerts.stream()
                .filter(alert -> status == null || alert.getStatus() == status)
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SosAlertResponse cancel(
            UUID circleId,
            UUID alertId,
            String email
    ) {
        User user = getUser(email);
        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.SOS,
                PermissionMatrix.Action.CANCEL
        );

        SosAlert alert = getAlert(circleId, alertId);

        if (alert.getStatus() != SosStatus.ACTIVE) {
            throw new SosStateConflictException("Тревога уже завершена");
        }

        Instant now = Instant.now();

        if (now.isAfter(alert.getCreatedAt().plusSeconds(10))) {
            throw new SosStateConflictException(
                    "Отменить тревогу можно только в течение первых 10 секунд"
            );
        }

        alert.setStatus(SosStatus.CANCELLED);
        alert.setCancelledAt(now);
        alert.setCancelledBy(user.getId());

        return toResponse(sosAlertRepository.save(alert));
    }

    @Transactional
    public SosAlertResponse resolve(
            UUID circleId,
            UUID alertId,
            String email
    ) {
        User user = getUser(email);
        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.SOS,
                PermissionMatrix.Action.RESOLVE
        );

        SosAlert alert = getAlert(circleId, alertId);

        if (alert.getStatus() != SosStatus.ACTIVE) {
            throw new SosStateConflictException("Тревога уже завершена");
        }

        alert.setStatus(SosStatus.RESOLVED);
        alert.setResolvedAt(Instant.now());
        alert.setResolvedBy(user.getId());

        return toResponse(sosAlertRepository.save(alert));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new SosAlertNotFoundException());
    }

    private SosAlert getAlert(UUID circleId, UUID alertId) {
        return sosAlertRepository.findByIdAndCircleId(alertId, circleId)
                .orElseThrow(SosAlertNotFoundException::new);
    }

    private SosAlertResponse toResponse(SosAlert alert) {
        UserRef createdBy = toUserRef(alert.getCreatedBy());
        UserRef resolvedBy = toUserRef(alert.getResolvedBy());
        UserRef cancelledBy = toUserRef(alert.getCancelledBy());

        return SosAlertResponse.from(
                alert, createdBy, resolvedBy, cancelledBy
        );
    }

    private UserRef toUserRef(UUID userId) {
        if (userId == null) {
            return null;
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new SosAlertNotFoundException());

        return new UserRef(user.getId(), user.getName());
    }
}
