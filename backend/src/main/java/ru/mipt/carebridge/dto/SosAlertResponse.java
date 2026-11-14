package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.SosAlert;
import ru.mipt.carebridge.entity.SosStatus;

import java.time.Instant;
import java.util.UUID;
import java.util.List;

public class SosAlertResponse {

    private UUID id;
    private UUID circleId;
    private SosStatus status;
    private String comment;
    private String resolutionComment;
    private List<SosResponseDto> responses;
    private UserRef createdBy;
    private Instant createdAt;
    private Instant resolvedAt;
    private UserRef resolvedBy;
    private Instant cancelledAt;
    private UserRef cancelledBy;

    public SosAlertResponse() {
    }

    public static SosAlertResponse from(
            SosAlert alert,
            UserRef createdBy,
            UserRef resolvedBy,
            UserRef cancelledBy
    ) {
        SosAlertResponse response = new SosAlertResponse();
        response.setId(alert.getId());
        response.setCircleId(alert.getCircleId());
        response.setStatus(alert.getStatus());
        response.setComment(alert.getComment());
        response.setResolutionComment(alert.getResolutionComment());
        response.setCreatedBy(createdBy);
        response.setCreatedAt(alert.getCreatedAt());
        response.setResolvedAt(alert.getResolvedAt());
        response.setResolvedBy(resolvedBy);
        response.setCancelledAt(alert.getCancelledAt());
        response.setCancelledBy(cancelledBy);
        return response;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getCircleId() { return circleId; }
    public void setCircleId(UUID circleId) { this.circleId = circleId; }

    public SosStatus getStatus() { return status; }
    public void setStatus(SosStatus status) { this.status = status; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public UserRef getCreatedBy() { return createdBy; }
    public void setCreatedBy(UserRef createdBy) { this.createdBy = createdBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }

    public UserRef getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(UserRef resolvedBy) { this.resolvedBy = resolvedBy; }

    public Instant getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(Instant cancelledAt) { this.cancelledAt = cancelledAt; }

    public UserRef getCancelledBy() { return cancelledBy; }
    public void setCancelledBy(UserRef cancelledBy) { this.cancelledBy = cancelledBy; }

    public String getResolutionComment() {
        return resolutionComment;
    }

    public void setResolutionComment(String resolutionComment) {
        this.resolutionComment = resolutionComment;
    }

    public List<SosResponseDto> getResponses() {
        return responses;
    }

    public void setResponses(List<SosResponseDto> responses) {
        this.responses = responses;
    }
}