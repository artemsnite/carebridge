package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import ru.mipt.carebridge.dto.TransferOwnershipRequest;
import ru.mipt.carebridge.dto.UpdateMemberRoleRequest;
import ru.mipt.carebridge.dto.InvitableRole;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.CircleMemberService;
import ru.mipt.carebridge.service.PermissionMatrix;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CircleMemberServiceTests {

    @Mock
    private CircleMemberRepository circleMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PermissionMatrix permissionMatrix;

    private CircleMemberService service;

    private UUID circleId;
    private UUID ownerId;
    private UUID memberId;

    private User owner;
    private User member;

    @BeforeEach
    void setUp() {
        service = new CircleMemberService(
                circleMemberRepository,
                userRepository,
                permissionMatrix
        );

        circleId = UUID.randomUUID();
        ownerId = UUID.randomUUID();
        memberId = UUID.randomUUID();

        owner = createUser(ownerId, "owner@example.com", "Owner");
        member = createUser(memberId, "member@example.com", "Member");
    }

    @Test
    void memberCanLeaveCircle() {
        CircleMember membership = createMember(
                circleId,
                memberId,
                CircleRole.RELATIVE
        );

        when(userRepository.findByEmail(member.getEmail()))
                .thenReturn(Optional.of(member));

        when(circleMemberRepository.findByCircleIdAndUserId(
                circleId,
                memberId
        )).thenReturn(Optional.of(membership));

        service.removeMember(
                circleId,
                memberId,
                member.getEmail()
        );

        verify(circleMemberRepository).delete(membership);
    }

    @Test
    void ownerCannotLeaveCircle() {
        when(userRepository.findByEmail(owner.getEmail()))
                .thenReturn(Optional.of(owner));

        when(permissionMatrix.require(
                circleId,
                ownerId,
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.LEAVE
        )).thenReturn(CircleRole.OWNER);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.removeMember(
                        circleId,
                        ownerId,
                        owner.getEmail()
                )
        );

        assertEquals(409, exception.getStatusCode().value());

        verify(circleMemberRepository, never()).delete(any());
        verify(circleMemberRepository, never())
                .findByCircleIdAndUserId(any(), any());
    }

    @Test
    void ownerCanUpdateMemberRole() {
        CircleMember membership = createMember(
                circleId,
                memberId,
                CircleRole.RELATIVE
        );

        when(userRepository.findByEmail(owner.getEmail()))
                .thenReturn(Optional.of(owner));

        when(circleMemberRepository.findByCircleIdAndUserId(
                circleId,
                memberId
        )).thenReturn(Optional.of(membership));

        when(circleMemberRepository.saveAndFlush(membership))
                .thenReturn(membership);

        when(userRepository.findById(memberId))
                .thenReturn(Optional.of(member));

        UpdateMemberRoleRequest request = new UpdateMemberRoleRequest();
        request.setRole(InvitableRole.CAREGIVER);

        var response = service.updateMemberRole(
                circleId,
                memberId,
                request,
                owner.getEmail()
        );

        assertEquals(CircleRole.CAREGIVER, response.getRole());
    }

    @Test
    void ownerRoleCannotBeChanged() {
        CircleMember targetOwner = createMember(
                circleId,
                memberId,
                CircleRole.OWNER
        );

        when(userRepository.findByEmail(owner.getEmail()))
                .thenReturn(Optional.of(owner));

        when(permissionMatrix.require(
                circleId,
                ownerId,
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.UPDATE
        )).thenReturn(CircleRole.OWNER);

        when(circleMemberRepository.findByCircleIdAndUserId(
                circleId,
                memberId
        )).thenReturn(Optional.of(targetOwner));

        UpdateMemberRoleRequest request = new UpdateMemberRoleRequest();
        request.setRole(InvitableRole.CAREGIVER);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.updateMemberRole(
                        circleId,
                        memberId,
                        request,
                        owner.getEmail()
                )
        );

        assertEquals(409, exception.getStatusCode().value());

        verify(circleMemberRepository, never()).saveAndFlush(any());
    }

    @Test
    void ownershipTransferDemotesOldOwnerBeforePromotingNewOwner() {
        CircleMember oldOwner = createMember(
                circleId,
                ownerId,
                CircleRole.OWNER
        );

        CircleMember newOwner = createMember(
                circleId,
                memberId,
                CircleRole.RELATIVE
        );

        when(userRepository.findByEmail(owner.getEmail()))
                .thenReturn(Optional.of(owner));

        when(circleMemberRepository.findByCircleIdAndUserId(
                circleId,
                ownerId
        )).thenReturn(Optional.of(oldOwner));

        when(circleMemberRepository.findByCircleIdAndUserId(
                circleId,
                memberId
        )).thenReturn(Optional.of(newOwner));

        when(circleMemberRepository.findAllByCircleId(circleId))
                .thenReturn(List.of(oldOwner, newOwner));

        when(userRepository.findById(ownerId))
                .thenReturn(Optional.of(owner));

        when(userRepository.findById(memberId))
                .thenReturn(Optional.of(member));

        TransferOwnershipRequest request = new TransferOwnershipRequest();
        request.setUserId(memberId);

        var response = service.transferOwnership(
                circleId,
                request,
                owner.getEmail()
        );

        assertEquals(2, response.size());
        assertEquals(CircleRole.RELATIVE, oldOwner.getRole());
        assertEquals(CircleRole.OWNER, newOwner.getRole());

        InOrder order = inOrder(circleMemberRepository);

        order.verify(circleMemberRepository).saveAndFlush(oldOwner);
        order.verify(circleMemberRepository).saveAndFlush(newOwner);
    }

    private User createUser(UUID id, String email, String name) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(name);
        return user;
    }

    private CircleMember createMember(
            UUID circleId,
            UUID userId,
            CircleRole role
    ) {
        CircleMember member = new CircleMember();
        member.setCircleId(circleId);
        member.setUserId(userId);
        member.setRole(role);
        member.setJoinedAt(Instant.now());
        return member;
    }

    @Test
    void ownerCannotRemoveThemselves() {
        when(userRepository.findByEmail(owner.getEmail()))
                .thenReturn(Optional.of(owner));

        when(permissionMatrix.require(
                circleId,
                ownerId,
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.LEAVE
        )).thenReturn(CircleRole.OWNER);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.removeMember(
                        circleId,
                        ownerId,
                        owner.getEmail()
                )
        );

        assertEquals(409, exception.getStatusCode().value());

        verify(circleMemberRepository, never()).delete(any());
    }

    @Test
    void ownerCanTransferOwnershipToThemselvesWithoutChanges() {
        CircleMember currentOwner = createMember(
                circleId,
                ownerId,
                CircleRole.OWNER
        );

        when(userRepository.findByEmail(owner.getEmail()))
                .thenReturn(Optional.of(owner));

        when(permissionMatrix.require(
                circleId,
                ownerId,
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.UPDATE
        )).thenReturn(CircleRole.OWNER);

        when(circleMemberRepository.findByCircleIdAndUserId(
                circleId,
                ownerId
        )).thenReturn(Optional.of(currentOwner));

        when(circleMemberRepository.findAllByCircleId(circleId))
                .thenReturn(List.of(currentOwner));

        when(userRepository.findById(ownerId))
                .thenReturn(Optional.of(owner));

        TransferOwnershipRequest request = new TransferOwnershipRequest();
        request.setUserId(ownerId);

        var response = service.transferOwnership(
                circleId,
                request,
                owner.getEmail()
        );

        assertEquals(1, response.size());
        assertEquals(CircleRole.OWNER, response.get(0).getRole());
        assertEquals(CircleRole.OWNER, currentOwner.getRole());

        verify(circleMemberRepository, never()).saveAndFlush(any());
    }

    @Test
    void ownerCannotRemoveAnotherOwner() {
        CircleMember targetOwner = createMember(
                circleId,
                memberId,
                CircleRole.OWNER
        );

        when(userRepository.findByEmail(owner.getEmail()))
                .thenReturn(Optional.of(owner));

        when(permissionMatrix.require(
                circleId,
                ownerId,
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.DELETE
        )).thenReturn(CircleRole.OWNER);

        when(circleMemberRepository.findByCircleIdAndUserId(
                circleId,
                memberId
        )).thenReturn(Optional.of(targetOwner));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.removeMember(
                        circleId,
                        memberId,
                        owner.getEmail()
                )
        );

        assertEquals(409, exception.getStatusCode().value());

        verify(circleMemberRepository, never()).delete(any());
    }
}