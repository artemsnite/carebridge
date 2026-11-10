package ru.mipt.carebridge.entity;

import jakarta.persistence.*;
import ru.mipt.carebridge.dto.ConsentGrantedBy;
import ru.mipt.carebridge.dto.ConsentMethod;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "consents")
public class Consent {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "circle_id", nullable = false)
    private Circle circle;

    @Enumerated(EnumType.STRING)
    @Column(name = "granted_by", nullable = false, length = 32)
    private ConsentGrantedBy grantedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "method", nullable = false, length = 32)
    private ConsentMethod method;

    @Column(name = "granted_at", nullable = false)
    private Instant grantedAt;

    @Column(name = "note", length = 500)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by", nullable = false)
    private User recordedBy;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public Consent() {
    }

    public UUID getId() { return id; }
    public Circle getCircle() { return circle; }
    public ConsentGrantedBy getGrantedBy() { return grantedBy; }
    public ConsentMethod getMethod() { return method; }
    public Instant getGrantedAt() { return grantedAt; }
    public String getNote() { return note; }
    public User getRecordedBy() { return recordedBy; }
    public Instant getRecordedAt() { return recordedAt; }
    public Instant getRevokedAt() { return revokedAt; }

    public void setId(UUID id) { this.id = id; }
    public void setCircle(Circle circle) { this.circle = circle; }
    public void setGrantedBy(ConsentGrantedBy grantedBy) { this.grantedBy = grantedBy; }
    public void setMethod(ConsentMethod method) { this.method = method; }
    public void setGrantedAt(Instant grantedAt) { this.grantedAt = grantedAt; }
    public void setNote(String note) { this.note = note; }
    public void setRecordedBy(User recordedBy) { this.recordedBy = recordedBy; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
}