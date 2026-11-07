package ru.mipt.carebridge.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import ru.mipt.carebridge.dto.CreateInvitationRequest;
import ru.mipt.carebridge.dto.CreateInvitationResponse;
import ru.mipt.carebridge.dto.InvitationResponse;
import ru.mipt.carebridge.dto.InvitationPreviewResponse;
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
    public ResponseEntity<CreateInvitationResponse> createInvitation(
            @PathVariable UUID circleId,
            @Valid @RequestBody CreateInvitationRequest request,
            Authentication authentication
    ) {
        CreateInvitationResponse response =
                invitationService.createInvitation(
                        circleId,
                        request,
                        authentication.getName()
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/circles/{circleId}/invitations")
    public ResponseEntity<List<InvitationResponse>> listInvitations(
            @PathVariable UUID circleId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                invitationService.listInvitations(
                        circleId,
                        authentication.getName()
                )
        );
    }

    @DeleteMapping("/circles/{circleId}/invitations/{invitationId}")
    public ResponseEntity<InvitationResponse> revokeInvitation(
            @PathVariable UUID circleId,
            @PathVariable UUID invitationId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                invitationService.revokeInvitation(
                        circleId,
                        invitationId,
                        authentication.getName()
                )
        );
    }

    @GetMapping("/invitations/preview")
    public ResponseEntity<InvitationPreviewResponse> getInvitationPreview(
            @RequestParam String token
    ) {
        return ResponseEntity.ok(
                invitationService.getInvitationPreview(token)
        );
    }

    @PostMapping("/invitations/accept")
    public ResponseEntity<InvitationPreviewResponse> acceptInvitation(
            @RequestParam String token,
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