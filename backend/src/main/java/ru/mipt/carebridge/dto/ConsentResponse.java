package ru.mipt.carebridge.dto;

import java.time.Instant;
import java.util.UUID;

public class ConsentResponse {

    private UUID circleId;
    private ConsentGrantedBy grantedBy;
    private ConsentMethod method;
    private Instant grantedAt;
    private String note;
    private UserRef recordedBy;
    private Instant recordedAt;
    private Instant revokedAt;

    public ConsentResponse() {
    }

    public UUID getCircleId() {
        return circleId;
    }

    public void setCircleId(UUID circleId) {
        this.circleId = circleId;
    }

    public ConsentGrantedBy getGrantedBy() {
        return grantedBy;
    }

    public void setGrantedBy(ConsentGrantedBy grantedBy) {
        this.grantedBy = grantedBy;
    }

    public ConsentMethod getMethod() {
        return method;
    }

    public void setMethod(ConsentMethod method) {
        this.method = method;
    }

    public Instant getGrantedAt() {
        return grantedAt;
    }

    public void setGrantedAt(Instant grantedAt) {
        this.grantedAt = grantedAt;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public UserRef getRecordedBy() {
        return recordedBy;
    }

    public void setRecordedBy(UserRef recordedBy) {
        this.recordedBy = recordedBy;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public void setRecordedAt(Instant recordedAt) {
        this.recordedAt = recordedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }
}