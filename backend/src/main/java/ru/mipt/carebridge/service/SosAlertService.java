package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.CreateSosAlertRequest;
import ru.mipt.carebridge.dto.SosAlertResponse;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.entity.DiaryEntry;
import ru.mipt.carebridge.entity.SosAlert;
import ru.mipt.carebridge.entity.SosStatus;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.SosAlertNotFoundException;
import ru.mipt.carebridge.exception.SosStateConflictException;
import ru.mipt.carebridge.repository.DiaryEntryRepository;
import ru.mipt.carebridge.repository.SosAlertRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.entity.SosResponse;
import ru.mipt.carebridge.repository.SosResponseRepository;
import ru.mipt.carebridge.dto.SosResponseDto;
import ru.mipt.carebridge.entity.SosResponseKind;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SosAlertService {

    private final SosAlertRepository sosAlertRepository;
    private final PermissionMatrix permissionMatrix;
    private final UserRepository userRepository;
    private final SosResponseRepository sosResponseRepository;
    private final SosDispatchService sosDispatchService;
    private final DiaryEntryRepository diaryEntryRepository;

    public SosAlertService(
            SosAlertRepository sosAlertRepository,
            PermissionMatrix permissionMatrix,
            UserRepository userRepository,
            SosResponseRepository sosResponseRepository,
            SosDispatchService sosDispatchService,
            DiaryEntryRepository diaryEntryRepository
    ) {
        this.sosAlertRepository = sosAlertRepository;
        this.permissionMatrix = permissionMatrix;
        this.userRepository = userRepository;
        this.sosResponseRepository = sosResponseRepository;
        this.sosDispatchService = sosDispatchService;
        this.diaryEntryRepository = diaryEntryRepository;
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

        SosAlert saved = sosAlertRepository.save(alert);
        sosDispatchService.sendInitial(saved);
        return toResponse(saved);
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
        sosDispatchService.skipPendingRepeat(alertId);

        return toResponse(sosAlertRepository.save(alert));
    }

    @Transactional
    public SosAlertResponse resolve(
            UUID circleId,
            UUID alertId,
            String resolutionComment,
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
        alert.setResolutionComment(resolutionComment);
        diaryEntryRepository.save(DiaryEntry.fromResolvedSos(alert, user));
        sosDispatchService.skipPendingRepeat(alertId);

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

        List<SosResponseDto> responses = sosResponseRepository
                .findAllByAlertId(alert.getId())
                .stream()
                .map(response -> SosResponseDto.from(
                        response,
                        toUserRef(response.getUserId())
                ))
                .toList();

        SosAlertResponse result = SosAlertResponse.from(
                alert, createdBy, resolvedBy, cancelledBy
        );
        result.setResponses(responses);

        return result;
    }

    private UserRef toUserRef(UUID userId) {
        if (userId == null) {
            return null;
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new SosAlertNotFoundException());

        return new UserRef(user.getId(), user.getName());
    }

    @Transactional
    public SosAlertResponse respond(
            UUID circleId,
            UUID alertId,
            SosResponseKind kind,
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

        SosResponse savedResponse = sosResponseRepository
                .findByAlertIdAndUserId(alertId, user.getId())
                .orElseGet(() -> {
                    SosResponse newResponse = new SosResponse();
                    newResponse.setId(UUID.randomUUID());
                    newResponse.setAlertId(alertId);
                    newResponse.setUserId(user.getId());
                    newResponse.setRespondedAt(Instant.now());
                    return newResponse;
                });

        savedResponse.setKind(kind);
        savedResponse.setRespondedAt(Instant.now());

        sosResponseRepository.save(savedResponse);
        if (kind == SosResponseKind.GOING) {
            sosDispatchService.skipPendingRepeat(alertId);
        }

        return toResponse(alert);
    }
}
