package ru.mipt.carebridge.dto;

public class CreateInvitationResponse {

    private InvitationResponse invitation;
    private String inviteUrl;

    public CreateInvitationResponse() {
    }

    public InvitationResponse getInvitation() {
        return invitation;
    }

    public void setInvitation(InvitationResponse invitation) {
        this.invitation = invitation;
    }

    public String getInviteUrl() {
        return inviteUrl;
    }

    public void setInviteUrl(String inviteUrl) {
        this.inviteUrl = inviteUrl;
    }
}