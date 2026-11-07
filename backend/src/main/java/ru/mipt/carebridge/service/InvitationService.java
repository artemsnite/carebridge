package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.mipt.carebridge.entity.*;
import ru.mipt.carebridge.exception.*;
import ru.mipt.carebridge.repository.InvitationRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.dto.CreateInvitationRequest;
import ru.mipt.carebridge.dto.CreateInvitationResponse;
import ru.mipt.carebridge.dto.InvitationResponse;
import ru.mipt.carebridge.dto.InvitationPreviewResponse;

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
    private final InvitationEmailService invitationEmailService;
    private final String appUrl;

    public InvitationService(

            @org.springframework.beans.factory.annotation.Value("${carebridge.app-url}")
            String appUrl,
            InvitationRepository invitationRepository,
            CircleRepository circleRepository,
            CircleMemberRepository circleMemberRepository,
            UserRepository userRepository,
            PermissionMatrix permissionMatrix,
            VerificationTokenService verificationTokenService,
            InvitationEmailService invitationEmailService
    ) {
        this.appUrl = appUrl.replaceAll("/$", "");
        this.invitationRepository = invitationRepository;
        this.circleRepository = circleRepository;
        this.circleMemberRepository = circleMemberRepository;
        this.userRepository = userRepository;
        this.permissionMatrix = permissionMatrix;
        this.verificationTokenService = verificationTokenService;
        this.invitationEmailService = invitationEmailService;
    }

    @Transactional
    public CreateInvitationResponse createInvitation(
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

        if (request.getRole() == CircleRole.OWNER) {
            throw new IllegalArgumentException(
                    "Cannot invite a user as OWNER"
            );
        }

        Instant now = Instant.now();
        String rawToken = verificationTokenService.generateToken();

        String invitationEmail = request.getEmail();

        if (invitationEmail != null && !invitationEmail.isBlank()) {
            invitationEmail = invitationEmail.trim().toLowerCase(Locale.ROOT);
        } else {
            invitationEmail = null;
        }

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(creator);
        invitation.setTokenHash(
                verificationTokenService.hashToken(rawToken)
        );
        invitation.setEmail(invitationEmail);
        invitation.setRole(request.getRole());
        invitation.setCreatedAt(now);
        invitation.setExpiresAt(now.plus(Duration.ofDays(7)));

        invitation = invitationRepository.save(invitation);

        String inviteUrl = appUrl + "/invite/" + rawToken;

        if (invitationEmail != null) {
            invitationEmailService.sendInvitation(
                    invitationEmail,
                    circle.getName(),
                    creator.getName(),
                    inviteUrl
            );
        }

        CreateInvitationResponse response = new CreateInvitationResponse();
        response.setInvitation(InvitationResponse.from(invitation));
        response.setInviteUrl(inviteUrl);

        return response;
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> listInvitations(
            UUID circleId,
            String email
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
                .toList();
    }

    @Transactional
    public InvitationResponse revokeInvitation(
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
            throw new InvitationAlreadyAcceptedException();
        }

        if (invitation.getRevokedAt() != null) {
            throw new InvitationRevokedException();
        }

        if (!invitation.getExpiresAt().isAfter(Instant.now())) {
            throw new InvitationExpiredException();
        }

        invitation.setRevokedAt(Instant.now());

        Invitation savedInvitation = invitationRepository.save(invitation);

        return InvitationResponse.from(savedInvitation);
    }

    @Transactional(readOnly = true)
    public InvitationPreviewResponse getInvitationPreview(String token) {
        String tokenHash = verificationTokenService.hashToken(token);

        Invitation invitation = invitationRepository
                .findByTokenHashForUpdate(tokenHash)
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
    public InvitationPreviewResponse acceptInvitation(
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

        UUID circleId = invitation.getCircle().getId();

        if (!circleMemberRepository.existsByCircleIdAndUserId(
                circleId,
                user.getId()
        )) {
            CircleMember member = new CircleMember();

            member.setCircleId(circleId);
            member.setUserId(user.getId());
            member.setRole(invitation.getRole());
            member.setJoinedAt(Instant.now());

            circleMemberRepository.save(member);
        }

        invitation.setAcceptedAt(Instant.now());
        invitation.setAcceptedBy(user);

        invitationRepository.save(invitation);

        return InvitationPreviewResponse.from(invitation);
    }
}