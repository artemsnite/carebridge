package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import ru.mipt.carebridge.dto.CircleMemberResponse;
import ru.mipt.carebridge.dto.TransferOwnershipRequest;
import ru.mipt.carebridge.dto.UpdateMemberRoleRequest;
import ru.mipt.carebridge.service.CircleMemberService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles")
public class CircleMemberController {

    private final CircleMemberService circleMemberService;

    public CircleMemberController(
            CircleMemberService circleMemberService
    ) {
        this.circleMemberService = circleMemberService;
    }

    @GetMapping("/{circleId}/members")
    public ResponseEntity<List<CircleMemberResponse>> listMembers(
            @PathVariable UUID circleId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                circleMemberService.listMembers(
                        circleId,
                        authentication.getName()
                )
        );
    }

    @PatchMapping("/{circleId}/members/{userId}")
    public ResponseEntity<CircleMemberResponse> updateMemberRole(
            @PathVariable UUID circleId,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateMemberRoleRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                circleMemberService.updateMemberRole(
                        circleId,
                        userId,
                        request,
                        authentication.getName()
                )
        );
    }

    @DeleteMapping("/{circleId}/members/{userId}")
    public ResponseEntity<Void> removeMember(
            @PathVariable UUID circleId,
            @PathVariable UUID userId,
            Authentication authentication
    ) {
        circleMemberService.removeMember(
                circleId,
                userId,
                authentication.getName()
        );

        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{circleId}/owner")
    public ResponseEntity<List<CircleMemberResponse>> transferOwnership(
            @PathVariable UUID circleId,
            @Valid @RequestBody TransferOwnershipRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                circleMemberService.transferOwnership(
                        circleId,
                        request,
                        authentication.getName()
                )
        );
    }
}
