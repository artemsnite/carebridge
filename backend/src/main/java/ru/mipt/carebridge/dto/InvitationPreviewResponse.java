package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.Invitation;

import java.time.Instant;

public class InvitationPreviewResponse {

    private String circleName;
    private String careRecipientName;
    private InvitableRole role;
    private String invitedBy;
    private String email;
    private Instant expiresAt;

    public InvitationPreviewResponse() {
    }

    public static InvitationPreviewResponse from(Invitation invitation) {
        InvitationPreviewResponse response =
                new InvitationPreviewResponse();

        response.setCircleName(invitation.getCircle().getName());
        response.setCareRecipientName(
                invitation.getCircle().getCareRecipientName()
        );
        response.setRole(InvitableRole.valueOf(
                invitation.getRole().name()
        ));
        response.setInvitedBy(invitation.getCreatedBy().getName());
        response.setEmail(invitation.getEmail());
        response.setExpiresAt(invitation.getExpiresAt());

        return response;
    }

    public String getCircleName() {
        return circleName;
    }

    public void setCircleName(String circleName) {
        this.circleName = circleName;
    }

    public String getCareRecipientName() {
        return careRecipientName;
    }

    public void setCareRecipientName(String careRecipientName) {
        this.careRecipientName = careRecipientName;
    }

    public InvitableRole getRole() {
        return role;
    }

    public void setRole(InvitableRole role) {
        this.role = role;
    }

    public String getInvitedBy() {
        return invitedBy;
    }

    public void setInvitedBy(String invitedBy) {
        this.invitedBy = invitedBy;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }
}