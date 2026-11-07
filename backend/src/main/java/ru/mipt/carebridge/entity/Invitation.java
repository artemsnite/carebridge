package ru.mipt.carebridge.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.PostgreSQLEnumJdbcType;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "invitations")
public class Invitation {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "circle_id", nullable = false)
    private Circle circle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "email", length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "role", nullable = false, columnDefinition = "member_role")
    private CircleRole role;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accepted_by")
    private User acceptedBy;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public Invitation() {
    }

    public UUID getId() { return id; }
    public Circle getCircle() { return circle; }
    public User getCreatedBy() { return createdBy; }
    public String getTokenHash() { return tokenHash; }
    public String getEmail() { return email; }
    public CircleRole getRole() { return role; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public User getAcceptedBy() { return acceptedBy; }
    public Instant getRevokedAt() { return revokedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setId(UUID id) { this.id = id; }
    public void setCircle(Circle circle) { this.circle = circle; }
    public void setCreatedBy(User createdBy) { this.createdBy = createdBy; }
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
    public void setEmail(String email) { this.email = email; }
    public void setRole(CircleRole role) { this.role = role; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
    public void setAcceptedAt(Instant acceptedAt) { this.acceptedAt = acceptedAt; }
    public void setAcceptedBy(User acceptedBy) { this.acceptedBy = acceptedBy; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}