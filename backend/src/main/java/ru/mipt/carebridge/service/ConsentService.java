package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.dto.ConsentResponse;
import ru.mipt.carebridge.dto.RecordConsentRequest;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.Consent;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.exception.ConsentNotFoundException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.ConsentRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Instant;
import java.util.UUID;

@Service
public class ConsentService {

    private final ConsentRepository consentRepository;
    private final CircleRepository circleRepository;
    private final UserRepository userRepository;
    private final PermissionMatrix permissionMatrix;

    public ConsentService(
            ConsentRepository consentRepository,
            CircleRepository circleRepository,
            UserRepository userRepository,
            PermissionMatrix permissionMatrix
    ) {
        this.consentRepository = consentRepository;
        this.circleRepository = circleRepository;
        this.userRepository = userRepository;
        this.permissionMatrix = permissionMatrix;
    }

    @Transactional(readOnly = true)
    public ConsentResponse getConsent(UUID circleId, String email) {
        User user = findUser(email);

        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.CONSENT,
                PermissionMatrix.Action.READ
        );

        Consent consent = consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId)
                .orElseThrow(ConsentNotFoundException::new);

        return toResponse(consent);
    }

    @Transactional
    public ConsentResponse recordConsent(
            UUID circleId,
            RecordConsentRequest request,
            String email
    ) {
        User user = findUser(email);

        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.CONSENT,
                PermissionMatrix.Action.UPDATE
        );

        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(CircleNotFoundException::new);

        Instant now = Instant.now();

        Consent consent = consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId)
                .orElseGet(() -> {
                    Consent newConsent = new Consent();
                    newConsent.setId(UUID.randomUUID());
                    newConsent.setCircle(circle);
                    return newConsent;
                });

        consent.setGrantedBy(request.getGrantedBy());
        consent.setMethod(request.getMethod());
        consent.setGrantedAt(request.getGrantedAt());
        consent.setNote(request.getNote());
        consent.setRecordedBy(user);
        consent.setRecordedAt(now);
        consent.setRevokedAt(null);

        return toResponse(consentRepository.save(consent));
    }

    @Transactional
    public void revokeConsent(UUID circleId, String email) {
        User user = findUser(email);

        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.CONSENT,
                PermissionMatrix.Action.UPDATE
        );

        Consent consent = consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId)
                .orElseThrow(ConsentNotFoundException::new);

        consent.setRevokedAt(Instant.now());
        consentRepository.save(consent);
    }

    private User findUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);
    }

    private ConsentResponse toResponse(Consent consent) {
        ConsentResponse response = new ConsentResponse();

        response.setCircleId(consent.getCircle().getId());
        response.setGrantedBy(consent.getGrantedBy());
        response.setMethod(consent.getMethod());
        response.setGrantedAt(consent.getGrantedAt());
        response.setNote(consent.getNote());
        response.setRecordedBy(new UserRef(
                consent.getRecordedBy().getId(),
                consent.getRecordedBy().getName()
        ));
        response.setRecordedAt(consent.getRecordedAt());

        if (consent.getRevokedAt() != null) {
            response.setRevokedAt(consent.getRevokedAt());
        }

        return response;
    }
}