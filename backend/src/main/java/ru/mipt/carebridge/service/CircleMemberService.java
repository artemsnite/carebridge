package ru.mipt.carebridge.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ru.mipt.carebridge.dto.CircleMemberResponse;
import ru.mipt.carebridge.dto.InvitableRole;
import ru.mipt.carebridge.dto.TransferOwnershipRequest;
import ru.mipt.carebridge.dto.UpdateMemberRoleRequest;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.util.List;
import java.util.UUID;

@Service
public class CircleMemberService {

    private final CircleMemberRepository circleMemberRepository;
    private final UserRepository userRepository;
    private final PermissionMatrix permissionMatrix;

    public CircleMemberService(
            CircleMemberRepository circleMemberRepository,
            UserRepository userRepository,
            PermissionMatrix permissionMatrix
    ) {
        this.circleMemberRepository = circleMemberRepository;
        this.userRepository = userRepository;
        this.permissionMatrix = permissionMatrix;
    }

    @Transactional(readOnly = true)
    public List<CircleMemberResponse> listMembers(
            UUID circleId,
            String email
    ) {
        User actor = getUser(email);

        permissionMatrix.require(
                circleId,
                actor.getId(),
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.READ
        );

        return circleMemberRepository.findAllByCircleId(circleId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CircleMemberResponse updateMemberRole(
            UUID circleId,
            UUID targetUserId,
            UpdateMemberRoleRequest request,
            String email
    ) {
        User actor = getUser(email);

        permissionMatrix.require(
                circleId,
                actor.getId(),
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.UPDATE
        );

        CircleMember target = getMember(circleId, targetUserId);

        if (target.getRole() == CircleRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "owner-role-immutable"
            );
        }

        InvitableRole requestedRole = request.getRole();

        target.setRole(CircleRole.valueOf(requestedRole.name()));

        return toResponse(circleMemberRepository.saveAndFlush(target));
    }

    @Transactional
    public void removeMember(
            UUID circleId,
            UUID targetUserId,
            String email
    ) {
        User actor = getUser(email);

        if (actor.getId().equals(targetUserId)) {
            CircleRole actorRole = permissionMatrix.require(
                    circleId,
                    actor.getId(),
                    PermissionMatrix.Section.CIRCLE,
                    PermissionMatrix.Action.LEAVE
            );

            if (actorRole == CircleRole.OWNER) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "owner-cannot-leave"
                );
            }

            CircleMember target = getMember(circleId, targetUserId);
            circleMemberRepository.delete(target);
            return;
        }

        permissionMatrix.require(
                circleId,
                actor.getId(),
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.DELETE
        );

        CircleMember target = getMember(circleId, targetUserId);

        if (target.getRole() == CircleRole.OWNER) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "owner-cannot-leave"
            );
        }

        circleMemberRepository.delete(target);
    }

    @Transactional
    public List<CircleMemberResponse> transferOwnership(
            UUID circleId,
            TransferOwnershipRequest request,
            String email
    ) {
        User actor = getUser(email);

        permissionMatrix.require(
                circleId,
                actor.getId(),
                PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.UPDATE
        );

        CircleMember currentOwner = getMember(circleId, actor.getId());
        CircleMember newOwner = getMember(circleId, request.getUserId());

        if (currentOwner.getUserId().equals(newOwner.getUserId())) {
            return getMemberResponses(circleId);
        }

        currentOwner.setRole(CircleRole.RELATIVE);
        circleMemberRepository.saveAndFlush(currentOwner);

        newOwner.setRole(CircleRole.OWNER);
        circleMemberRepository.saveAndFlush(newOwner);

        return getMemberResponses(circleId);
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);
    }

    private CircleMember getMember(UUID circleId, UUID userId) {
        return circleMemberRepository
                .findByCircleIdAndUserId(circleId, userId)
                .orElseThrow(CircleNotFoundException::new);
    }

    private CircleMemberResponse toResponse(CircleMember member) {
        User user = userRepository.findById(member.getUserId())
                .orElseThrow(UserNotFoundException::new);

        return CircleMemberResponse.from(member, user);
    }

    private List<CircleMemberResponse> getMemberResponses(UUID circleId) {
        return circleMemberRepository.findAllByCircleId(circleId)
                .stream()
                .map(this::toResponse)
                .toList();
    }
}
