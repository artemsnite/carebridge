package ru.mipt.carebridge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    private UUID id;

    @Column(name = "event_key", nullable = false, length = 200)
    private String eventKey;

    @Column(name = "circle_id", nullable = false)
    private UUID circleId;

    @Column(name = "recipient_id", nullable = false)
    private UUID recipientId;

    @Column(nullable = false, length = 16)
    private String channel;

    @Column(nullable = false, length = 32)
    private String type;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "text")
    private String body;

    @Column(name = "intake_id")
    private UUID intakeId;

    @Column(name = "alert_id")
    private UUID alertId;

    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "task_id")
    private UUID taskId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "delivery_status", nullable = false, length = 16)
    private String deliveryStatus;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    protected Notification() {
    }

    public UUID getId() {
        return id;
    }

    public UUID getCircleId() {
        return circleId;
    }

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public UUID getIntakeId() {
        return intakeId;
    }

    public UUID getAlertId() {
        return alertId;
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getTaskId() {
        return taskId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }
}
