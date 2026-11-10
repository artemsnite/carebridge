package ru.mipt.carebridge.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import ru.mipt.carebridge.dto.*;
import ru.mipt.carebridge.service.InvitationService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/circles/{circleId}/invitations")
    public ResponseEntity<InvitationResponse> createInvitation(
            @PathVariable UUID circleId,
            @Valid @RequestBody CreateInvitationRequest request,
            Authentication authentication
    ) {
        InvitationResponse response = invitationService.createInvitation(
                circleId,
                request,
                authentication.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/circles/{circleId}/invitations")
    public ResponseEntity<List<InvitationResponse>> listInvitations(
            @PathVariable UUID circleId,
            @RequestParam(required = false) InvitationStatus status,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                invitationService.listInvitations(
                        circleId,
                        authentication.getName(),
                        status
                )
        );
    }

    @DeleteMapping("/circles/{circleId}/invitations/{invitationId}")
    public ResponseEntity<Void> revokeInvitation(
            @PathVariable UUID circleId,
            @PathVariable UUID invitationId,
            Authentication authentication
    ) {
        invitationService.revokeInvitation(
                circleId,
                invitationId,
                authentication.getName()
        );

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/invitations/{token}")
    public ResponseEntity<InvitationPreviewResponse> getInvitationPreview(
            @PathVariable String token
    ) {
        return ResponseEntity.ok(
                invitationService.getInvitationPreview(token)
        );
    }

    @PostMapping("/invitations/{token}/accept")
    public ResponseEntity<CircleResponse> acceptInvitation(
            @PathVariable String token,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                invitationService.acceptInvitation(
                        token,
                        authentication.getName()
                )
        );
    }
}