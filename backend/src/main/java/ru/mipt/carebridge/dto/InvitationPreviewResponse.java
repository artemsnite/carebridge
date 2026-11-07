package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.Invitation;
import ru.mipt.carebridge.entity.CircleRole;

import java.time.Instant;

public class InvitationPreviewResponse {

    private String circleName;
    private String inviterName;
    private CircleRole role;
    private Instant expiresAt;

    public InvitationPreviewResponse() {
    }

    public static InvitationPreviewResponse from(Invitation invitation) {
        InvitationPreviewResponse response =
                new InvitationPreviewResponse();

        response.setCircleName(invitation.getCircle().getName());
        response.setInviterName(invitation.getCreatedBy().getName());
        response.setRole(invitation.getRole());
        response.setExpiresAt(invitation.getExpiresAt());

        return response;
    }

    public String getCircleName() {
        return circleName;
    }

    public void setCircleName(String circleName) {
        this.circleName = circleName;
    }

    public String getInviterName() {
        return inviterName;
    }

    public void setInviterName(String inviterName) {
        this.inviterName = inviterName;
    }

    public CircleRole getRole() {
        return role;
    }

    public void setRole(CircleRole role) {
        this.role = role;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }
}