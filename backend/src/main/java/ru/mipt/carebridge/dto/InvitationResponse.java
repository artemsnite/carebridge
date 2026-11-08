package ru.mipt.carebridge.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import ru.mipt.carebridge.entity.Invitation;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class InvitationResponse {

    private UUID id;
    private UUID circleId;
    private String email;
    private InvitableRole role;
    private InvitationStatus status;
    private String token;
    private Instant expiresAt;
    private Instant acceptedAt;
    private UserRef createdBy;
    private Instant createdAt;

    public InvitationResponse() {
    }

    public static InvitationResponse from(Invitation invitation) {
        return from(invitation, null);
    }

    public static InvitationResponse from(
            Invitation invitation,
            String token
    ) {
        InvitationResponse response = new InvitationResponse();

        response.setId(invitation.getId());
        response.setCircleId(invitation.getCircle().getId());
        response.setEmail(invitation.getEmail());
        response.setRole(
                InvitableRole.valueOf(invitation.getRole().name())
        );
        response.setStatus(determineStatus(invitation));
        response.setToken(token);
        response.setExpiresAt(invitation.getExpiresAt());
        response.setAcceptedAt(invitation.getAcceptedAt());
        response.setCreatedBy(new UserRef(
                invitation.getCreatedBy().getId(),
                invitation.getCreatedBy().getName()
        ));
        response.setCreatedAt(invitation.getCreatedAt());

        return response;
    }

    private static InvitationStatus determineStatus(Invitation invitation) {
        if (invitation.getAcceptedAt() != null) {
            return InvitationStatus.ACCEPTED;
        }

        if (invitation.getRevokedAt() != null) {
            return InvitationStatus.REVOKED;
        }

        if (!invitation.getExpiresAt().isAfter(Instant.now())) {
            return InvitationStatus.EXPIRED;
        }

        return InvitationStatus.PENDING;
    }

    // Getters and setters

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

    public InvitableRole getRole() {
        return role;
    }

    public void setRole(InvitableRole role) {
        this.role = role;
    }

    public InvitationStatus getStatus() {
        return status;
    }

    public void setStatus(InvitationStatus status) {
        this.status = status;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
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

    public UserRef getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(UserRef createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}