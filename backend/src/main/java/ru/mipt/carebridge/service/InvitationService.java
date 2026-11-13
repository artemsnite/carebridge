package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import ru.mipt.carebridge.event.InvitationCreatedEvent;

import ru.mipt.carebridge.dto.*;
import ru.mipt.carebridge.entity.*;
import ru.mipt.carebridge.exception.*;
import ru.mipt.carebridge.repository.InvitationRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.repository.ConsentRepository;


import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.List;

@Service
public class InvitationService {

    private final InvitationRepository invitationRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final UserRepository userRepository;
    private final PermissionMatrix permissionMatrix;
    private final VerificationTokenService verificationTokenService;
    private final ApplicationEventPublisher eventPublisher;
    private final String appUrl;
    private final ConsentRepository consentRepository;

    public InvitationService(

            @org.springframework.beans.factory.annotation.Value("${carebridge.app-url}")
            String appUrl,
            InvitationRepository invitationRepository,
            CircleRepository circleRepository,
            CircleMemberRepository circleMemberRepository,
            UserRepository userRepository,
            PermissionMatrix permissionMatrix,
            VerificationTokenService verificationTokenService,
            ApplicationEventPublisher eventPublisher,
            ConsentRepository consentRepository
    ) {
        this.appUrl = appUrl.replaceAll("/$", "");
        this.invitationRepository = invitationRepository;
        this.circleRepository = circleRepository;
        this.circleMemberRepository = circleMemberRepository;
        this.userRepository = userRepository;
        this.permissionMatrix = permissionMatrix;
        this.verificationTokenService = verificationTokenService;
        this.eventPublisher = eventPublisher;
        this.consentRepository = consentRepository;
    }

    @Transactional
    public InvitationResponse createInvitation(
            UUID circleId,
            CreateInvitationRequest request,
            String email
    ) {
        User creator = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        permissionMatrix.require(
                circleId,
                creator.getId(),
                PermissionMatrix.Section.INVITATION,
                PermissionMatrix.Action.CREATE
        );

        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(CircleNotFoundException::new);

        Instant now = Instant.now();

        String invitationEmail = request.getEmail();

        if (invitationEmail != null && !invitationEmail.isBlank()) {
            invitationEmail = invitationEmail.trim().toLowerCase(Locale.ROOT);
        } else {
            invitationEmail = null;
        }

        if (invitationEmail != null) {
            userRepository.findByEmail(invitationEmail)
                    .ifPresent(invitedUser -> {
                        if (circleMemberRepository.existsByCircleIdAndUserId(
                                circleId,
                                invitedUser.getId()
                        )) {
                            throw new AlreadyMemberException();
                        }
                    });
        }

        if (invitationEmail != null
                && invitationRepository
                .existsByCircle_IdAndEmailIgnoreCaseAndAcceptedAtIsNullAndRevokedAtIsNullAndExpiresAtAfter(
                        circleId,
                        invitationEmail,
                        now
                )) {
            throw new AlreadyInvitedException();
        }

        String rawToken = verificationTokenService.generateToken();

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(creator);
        invitation.setTokenHash(
                verificationTokenService.hashToken(rawToken)
        );
        invitation.setEmail(invitationEmail);

        CircleRole invitationRole = switch (request.getRole()) {
            case RELATIVE -> CircleRole.RELATIVE;
            case CAREGIVER -> CircleRole.CAREGIVER;
            case RECIPIENT -> CircleRole.RECIPIENT;
        };

        invitation.setRole(invitationRole);
        invitation.setCreatedAt(now);
        invitation.setExpiresAt(now.plus(Duration.ofDays(7)));

        invitation = invitationRepository.save(invitation);

        String inviteUrl = appUrl + "/invite/" + rawToken;

        if (invitationEmail != null) {
            eventPublisher.publishEvent(
                    new InvitationCreatedEvent(
                            invitationEmail,
                            circle.getName(),
                            creator.getName(),
                            inviteUrl
                    )
            );
        }

        return InvitationResponse.from(invitation, rawToken);
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> listInvitations(
            UUID circleId,
            String email,
            InvitationStatus status
    ) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.INVITATION,
                PermissionMatrix.Action.READ
        );

        return invitationRepository
                .findAllByCircle_IdOrderByCreatedAtDesc(circleId)
                .stream()
                .map(InvitationResponse::from)
                .filter(response ->
                        status == null || response.getStatus() == status
                )
                .toList();
    }

    @Transactional
    public void revokeInvitation(
            UUID circleId,
            UUID invitationId,
            String email
    ) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        permissionMatrix.require(
                circleId,
                user.getId(),
                PermissionMatrix.Section.INVITATION,
                PermissionMatrix.Action.DELETE
        );

        Invitation invitation = invitationRepository
                .findByIdAndCircle_Id(invitationId, circleId)
                .orElseThrow(InvitationNotFoundException::new);

        if (invitation.getAcceptedAt() != null) {
            throw new InvitationNotPendingException();
        }

        if (invitation.getRevokedAt() != null) {
            throw new InvitationNotPendingException();
        }

        if (!invitation.getExpiresAt().isAfter(Instant.now())) {
            throw new InvitationNotPendingException();
        }

        invitation.setRevokedAt(Instant.now());
        invitationRepository.save(invitation);
    }

    @Transactional(readOnly = true)
    public InvitationPreviewResponse getInvitationPreview(String token) {
        String tokenHash = verificationTokenService.hashToken(token);

        Invitation invitation = invitationRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(InvitationNotFoundException::new);

        if (invitation.getRevokedAt() != null) {
            throw new InvitationRevokedException();
        }

        if (invitation.getAcceptedAt() != null) {
            throw new InvitationAlreadyAcceptedException();
        }

        if (!invitation.getExpiresAt().isAfter(Instant.now())) {
            throw new InvitationExpiredException();
        }

        return InvitationPreviewResponse.from(invitation);
    }

    @Transactional
    public CircleResponse acceptInvitation(
            String token,
            String email
    ) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        if (!user.isEmailVerified()) {
            throw new EmailNotVerifiedException();
        }

        String tokenHash = verificationTokenService.hashToken(token);

        Invitation invitation = invitationRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(InvitationNotFoundException::new);

        if (invitation.getRevokedAt() != null) {
            throw new InvitationRevokedException();
        }

        UUID circleId = invitation.getCircle().getId();

        if (circleMemberRepository.existsByCircleIdAndUserId(
                circleId,
                user.getId()
        )) {
            throw new AlreadyMemberException();
        }

        if (invitation.getAcceptedAt() != null) {
            throw new InvitationAlreadyAcceptedException();
        }

        if (!invitation.getExpiresAt().isAfter(Instant.now())) {
            throw new InvitationExpiredException();
        }

        if (invitation.getEmail() != null
                && !invitation.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new InvitationEmailMismatchException();
        }

        CircleMember member = new CircleMember();

        member.setCircleId(circleId);
        member.setUserId(user.getId());
        member.setRole(invitation.getRole());
        member.setJoinedAt(Instant.now());

        circleMemberRepository.save(member);

        invitation.setAcceptedAt(Instant.now());
        invitation.setAcceptedBy(user);

        invitationRepository.save(invitation);

        return CircleResponse.from(
                invitation.getCircle(),
                invitation.getRole(),
                (int) circleMemberRepository.countByCircleId(circleId),
                consentRepository
                        .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId)
                        .isPresent()
        );
    }
}