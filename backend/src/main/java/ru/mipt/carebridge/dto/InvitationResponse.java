package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.CircleRole;

import java.time.Instant;
import java.util.UUID;

public class InvitationResponse {

    private UUID id;
    private UUID circleId;
    private String email;
    private CircleRole role;
    private Instant expiresAt;
    private Instant acceptedAt;
    private Instant revokedAt;
    private Instant createdAt;

    public InvitationResponse() {
    }

    public static InvitationResponse from(
            ru.mipt.carebridge.entity.Invitation invitation
    ) {
        InvitationResponse response = new InvitationResponse();

        response.setId(invitation.getId());
        response.setCircleId(invitation.getCircle().getId());
        response.setEmail(invitation.getEmail());
        response.setRole(invitation.getRole());
        response.setExpiresAt(invitation.getExpiresAt());
        response.setAcceptedAt(invitation.getAcceptedAt());
        response.setRevokedAt(invitation.getRevokedAt());
        response.setCreatedAt(invitation.getCreatedAt());

        return response;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getCircleId() {
        return circleId;
    }

    public void setCircleId(UUID circleId) {
        this.circleId = circleId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(Instant acceptedAt) {
        this.acceptedAt = acceptedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}