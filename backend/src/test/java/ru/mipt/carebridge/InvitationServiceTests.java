package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import ru.mipt.carebridge.dto.*;
import ru.mipt.carebridge.entity.Invitation;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.InvitationRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.repository.ConsentRepository;
import ru.mipt.carebridge.service.InvitationService;
import ru.mipt.carebridge.service.PermissionMatrix;
import ru.mipt.carebridge.service.VerificationTokenService;
import org.springframework.context.ApplicationEventPublisher;
import ru.mipt.carebridge.event.InvitationCreatedEvent;

import org.junit.jupiter.api.Test;

import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.InvitationEmailMismatchException;
import ru.mipt.carebridge.exception.InvitationExpiredException;
import ru.mipt.carebridge.exception.InvitationRevokedException;
import ru.mipt.carebridge.exception.InvitationAlreadyAcceptedException;
import ru.mipt.carebridge.exception.InvitationNotFoundException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.eq;
import ru.mipt.carebridge.exception.EmailNotVerifiedException;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTests {

    @Mock
    private InvitationRepository invitationRepository;

    @Mock
    private CircleRepository circleRepository;

    @Mock
    private CircleMemberRepository circleMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PermissionMatrix permissionMatrix;

    @Mock
    private VerificationTokenService verificationTokenService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private ConsentRepository consentRepository;

    private InvitationService invitationService;

    @BeforeEach
    void setUp() {
        invitationService = new InvitationService(
                "http://localhost:8080",
                invitationRepository,
                circleRepository,
                circleMemberRepository,
                userRepository,
                permissionMatrix,
                verificationTokenService,
                eventPublisher,
                consentRepository
        );
    }

    @Test
    void createInvitationShouldSaveInvitation() {
        UUID circleId = UUID.randomUUID();

        User creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setEmail("owner@mail.com");
        creator.setName("Test Owner");

        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setName("Test Circle");

        CreateInvitationRequest request = new CreateInvitationRequest();
        request.setRole(InvitableRole.RELATIVE);

        when(userRepository.findByEmail("owner@mail.com"))
                .thenReturn(Optional.of(creator));

        when(circleRepository.findById(circleId))
                .thenReturn(Optional.of(circle));

        when(verificationTokenService.generateToken())
                .thenReturn("test-token");

        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");

        when(invitationRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        InvitationResponse response = invitationService.createInvitation(
                circleId,
                request,
                "owner@mail.com"
        );

        assertNotNull(response);
        assertNotNull(response.getId());
        assertEquals(circleId, response.getCircleId());
        assertEquals("test-token", response.getToken());
        assertEquals(InvitationStatus.PENDING, response.getStatus());
        assertEquals(InvitableRole.RELATIVE, response.getRole());
        assertEquals(creator.getId(), response.getCreatedBy().getId());
        assertEquals("Test Owner", response.getCreatedBy().getName());

        verify(invitationRepository).save(any());
        verify(eventPublisher, never()).publishEvent(any(InvitationCreatedEvent.class));
    }

    @Test
    void createInvitationShouldSendEmailWhenEmailIsProvided() {
        UUID circleId = UUID.randomUUID();

        User creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setEmail("owner@mail.com");
        creator.setName("Owner");

        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setName("Test Circle");

        CreateInvitationRequest request = new CreateInvitationRequest();
        request.setRole(InvitableRole.RELATIVE);
        request.setEmail("relative@mail.com");

        when(userRepository.findByEmail("owner@mail.com"))
                .thenReturn(Optional.of(creator));
        when(circleRepository.findById(circleId))
                .thenReturn(Optional.of(circle));
        when(verificationTokenService.generateToken())
                .thenReturn("test-token");
        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");
        when(invitationRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        invitationService.createInvitation(
                circleId,
                request,
                "owner@mail.com"
        );

        verify(eventPublisher).publishEvent(argThat(
                (InvitationCreatedEvent event) ->
                        event.email().equals("relative@mail.com")
                                && event.circleName().equals("Test Circle")
                                && event.inviterName().equals("Owner")
                                && event.inviteUrl().equals("http://localhost:8080/invite/test-token")
        ));
    }

    @Test
    void listInvitationsShouldReturnInvitationsForCircle() {
        UUID circleId = UUID.randomUUID();

        User owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setEmail("owner@mail.com");

        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setName("Test Circle");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(owner);
        invitation.setEmail("relative@mail.com");
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now());
        invitation.setExpiresAt(Instant.now().plusSeconds(7 * 24 * 60 * 60));

        when(userRepository.findByEmail("owner@mail.com"))
                .thenReturn(Optional.of(owner));

        when(invitationRepository.findAllByCircle_IdOrderByCreatedAtDesc(circleId))
                .thenReturn(List.of(invitation));

        List<InvitationResponse> result =
                invitationService.listInvitations(circleId, "owner@mail.com", null);

        assertEquals(1, result.size());
        assertEquals("relative@mail.com", result.get(0).getEmail());
        assertEquals(InvitableRole.RELATIVE, result.get(0).getRole());

        verify(invitationRepository)
                .findAllByCircle_IdOrderByCreatedAtDesc(circleId);
    }

    @Test
    void listInvitationsShouldFilterByStatus() {
        UUID circleId = UUID.randomUUID();

        User owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setEmail("owner@mail.com");

        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setName("Test Circle");

        // Приглашение со статусом PENDING
        Invitation pendingInvitation = new Invitation();
        pendingInvitation.setId(UUID.randomUUID());
        pendingInvitation.setCircle(circle);
        pendingInvitation.setCreatedBy(owner);
        pendingInvitation.setEmail("pending@mail.com");
        pendingInvitation.setRole(CircleRole.RELATIVE);
        pendingInvitation.setCreatedAt(Instant.now());
        pendingInvitation.setExpiresAt(Instant.now().plusSeconds(3600));

        // Приглашение со статусом REVOKED
        Invitation revokedInvitation = new Invitation();
        revokedInvitation.setId(UUID.randomUUID());
        revokedInvitation.setCircle(circle);
        revokedInvitation.setCreatedBy(owner);
        revokedInvitation.setEmail("revoked@mail.com");
        revokedInvitation.setRole(CircleRole.RELATIVE);
        revokedInvitation.setCreatedAt(Instant.now());
        revokedInvitation.setExpiresAt(Instant.now().plusSeconds(3600));
        revokedInvitation.setRevokedAt(Instant.now());

        when(userRepository.findByEmail("owner@mail.com"))
                .thenReturn(Optional.of(owner));

        when(invitationRepository.findAllByCircle_IdOrderByCreatedAtDesc(circleId))
                .thenReturn(List.of(pendingInvitation, revokedInvitation));

        List<InvitationResponse> result = invitationService.listInvitations(
                circleId,
                "owner@mail.com",
                InvitationStatus.PENDING
        );

        assertEquals(1, result.size());
        assertEquals("pending@mail.com", result.get(0).getEmail());
        assertEquals(InvitationStatus.PENDING, result.get(0).getStatus());
    }

    @Test
    void revokeInvitationShouldSetRevokedAt() {
        UUID circleId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();

        User owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setEmail("owner@mail.com");

        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setName("Test Circle");

        Invitation invitation = new Invitation();
        invitation.setId(invitationId);
        invitation.setCircle(circle);
        invitation.setCreatedBy(owner);
        invitation.setEmail("relative@mail.com");
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now());
        invitation.setExpiresAt(Instant.now().plusSeconds(7 * 24 * 60 * 60));

        when(userRepository.findByEmail("owner@mail.com"))
                .thenReturn(Optional.of(owner));

        when(invitationRepository.findByIdAndCircle_Id(invitationId, circleId))
                .thenReturn(Optional.of(invitation));

        when(invitationRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        invitationService.revokeInvitation(
                circleId,
                invitationId,
                "owner@mail.com"
        );

        assertNotNull(invitation.getRevokedAt());

        verify(invitationRepository).save(invitation);
    }

    @Test
    void getInvitationPreviewShouldReturnInvitationDetails() {
        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName("Test Circle");
        circle.setCareRecipientName("Recipient");

        User creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setName("Owner");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(creator);
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now());
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));

        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");

        when(invitationRepository.findByTokenHash("hashed-token"))
                .thenReturn(Optional.of(invitation));

        InvitationPreviewResponse response =
                invitationService.getInvitationPreview("test-token");

        assertEquals("Test Circle", response.getCircleName());
        assertEquals("Owner", response.getInvitedBy());
        assertEquals(InvitableRole.RELATIVE, response.getRole());
        assertEquals(invitation.getExpiresAt(), response.getExpiresAt());
        assertEquals("Recipient", response.getCareRecipientName());
    }

    @Test
    void acceptInvitationShouldAddUserToCircle() {
        UUID circleId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setEmail("relative@mail.com");
        user.setEmailVerified(true);

        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setName("Test Circle");
        circle.setCareRecipientName("Recipient");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(new User());
        invitation.setEmail("relative@mail.com");
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now());
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));

        when(userRepository.findByEmail("relative@mail.com"))
                .thenReturn(Optional.of(user));
        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");
        when(invitationRepository.findByTokenHashForUpdate("hashed-token"))
                .thenReturn(Optional.of(invitation));

        when(circleMemberRepository.existsByCircleIdAndUserId(circleId, userId))
                .thenReturn(false);

        when(invitationRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CircleResponse response = invitationService.acceptInvitation(
                        "test-token",
                        "relative@mail.com"
                );

        assertEquals("Test Circle", response.getName());
        assertEquals(CircleRole.RELATIVE, response.getRole());
        assertNotNull(invitation.getAcceptedAt());
        assertEquals(userId, invitation.getAcceptedBy().getId());

        verify(circleMemberRepository).save(any());
        verify(invitationRepository).save(invitation);
    }

    @Test
    void acceptInvitationShouldRejectUnverifiedEmail() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("relative@mail.com");
        user.setEmailVerified(false);

        when(userRepository.findByEmail("relative@mail.com"))
                .thenReturn(Optional.of(user));

        assertThrows(
                EmailNotVerifiedException.class,
                () -> invitationService.acceptInvitation(
                        "test-token",
                        "relative@mail.com"
                )
        );

        verifyNoInteractions(invitationRepository);
        verifyNoInteractions(circleMemberRepository);
    }

    @Test
    void acceptInvitationShouldRejectDifferentEmail() {
        UUID circleId = UUID.randomUUID();

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("other@mail.com");
        user.setEmailVerified(true);

        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setName("Test Circle");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(new User());
        invitation.setEmail("relative@mail.com");
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now());
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));

        when(userRepository.findByEmail("other@mail.com"))
                .thenReturn(Optional.of(user));
        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");
        when(invitationRepository.findByTokenHashForUpdate("hashed-token"))
                .thenReturn(Optional.of(invitation));

        assertThrows(
                InvitationEmailMismatchException.class,
                () -> invitationService.acceptInvitation(
                        "test-token",
                        "other@mail.com"
                )
        );

        verify(circleMemberRepository, never()).save(any());
        verify(invitationRepository, never()).save(any());
    }

    @Test
    void getInvitationPreviewShouldRejectExpiredInvitation() {
        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName("Test Circle");

        User creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setName("Owner");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(creator);
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now().minusSeconds(10 * 86400));
        invitation.setExpiresAt(Instant.now().minusSeconds(3600));

        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");

        when(invitationRepository.findByTokenHash("hashed-token"))
                .thenReturn(Optional.of(invitation));

        assertThrows(
                InvitationExpiredException.class,
                () -> invitationService.getInvitationPreview("test-token")
        );
    }

    @Test
    void getInvitationPreviewShouldRejectRevokedInvitation() {
        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName("Test Circle");

        User creator = new User();
        creator.setId(UUID.randomUUID());
        creator.setName("Owner");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(creator);
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now());
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));
        invitation.setRevokedAt(Instant.now());

        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");

            when(invitationRepository.findByTokenHash("hashed-token"))
                .thenReturn(Optional.of(invitation));

        assertThrows(
                InvitationRevokedException.class,
                () -> invitationService.getInvitationPreview("test-token")
        );
    }

    @Test
    void acceptInvitationShouldRejectAlreadyAcceptedInvitation() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("relative@mail.com");
        user.setEmailVerified(true);

        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName("Test Circle");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(new User());
        invitation.setEmail("relative@mail.com");
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now());
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));
        invitation.setAcceptedAt(Instant.now());

        when(userRepository.findByEmail("relative@mail.com"))
                .thenReturn(Optional.of(user));
        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");
        when(invitationRepository.findByTokenHashForUpdate("hashed-token"))
                .thenReturn(Optional.of(invitation));

        assertThrows(
                InvitationAlreadyAcceptedException.class,
                () -> invitationService.acceptInvitation(
                        "test-token",
                        "relative@mail.com"
                )
        );

        verify(circleMemberRepository, never()).save(any());
        verify(invitationRepository, never()).save(any());
    }

    @Test
    void getInvitationPreviewShouldRejectUnknownToken() {
        when(verificationTokenService.hashToken("unknown-token"))
                .thenReturn("unknown-hash");

        when(invitationRepository.findByTokenHash("unknown-hash"))
                .thenReturn(Optional.empty());

        assertThrows(
                InvitationNotFoundException.class,
                () -> invitationService.getInvitationPreview("unknown-token")
        );
    }

    @Test
    void acceptInvitationShouldRejectExpiredInvitation() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("relative@mail.com");
        user.setEmailVerified(true);

        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName("Test Circle");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(new User());
        invitation.setEmail("relative@mail.com");
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now().minusSeconds(10 * 86400));
        invitation.setExpiresAt(Instant.now().minusSeconds(3600));

        when(userRepository.findByEmail("relative@mail.com"))
                .thenReturn(Optional.of(user));
        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");
        when(invitationRepository.findByTokenHashForUpdate("hashed-token"))
                .thenReturn(Optional.of(invitation));

        assertThrows(
                InvitationExpiredException.class,
                () -> invitationService.acceptInvitation(
                        "test-token",
                        "relative@mail.com"
                )
        );

        verify(circleMemberRepository, never()).save(any());
        verify(invitationRepository, never()).save(any());
    }

    @Test
    void acceptInvitationShouldRejectRevokedInvitation() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("relative@mail.com");
        user.setEmailVerified(true);

        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName("Test Circle");

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setCircle(circle);
        invitation.setCreatedBy(new User());
        invitation.setEmail("relative@mail.com");
        invitation.setRole(CircleRole.RELATIVE);
        invitation.setCreatedAt(Instant.now());
        invitation.setExpiresAt(Instant.now().plusSeconds(3600));
        invitation.setRevokedAt(Instant.now());

        when(userRepository.findByEmail("relative@mail.com"))
                .thenReturn(Optional.of(user));
        when(verificationTokenService.hashToken("test-token"))
                .thenReturn("hashed-token");
        when(invitationRepository.findByTokenHashForUpdate("hashed-token"))
                .thenReturn(Optional.of(invitation));

        assertThrows(
                InvitationRevokedException.class,
                () -> invitationService.acceptInvitation(
                        "test-token",
                        "relative@mail.com"
                )
        );

        verify(circleMemberRepository, never()).save(any());
        verify(invitationRepository, never()).save(any());
    }
}