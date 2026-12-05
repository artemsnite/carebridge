package ru.mipt.carebridge.entity;

import jakarta.persistence.*;
import ru.mipt.carebridge.dto.TaskRequest;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tasks")
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID circleId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 1000)
    private String description;

    private Instant dueAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TaskCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TaskStatus status;

    @Column(nullable = false)
    private UUID createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @Column(length = 500)
    private String photoKey;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant completedAt;

    protected Task() {}

    public Task(UUID circleId, UUID createdBy, Instant createdAt, TaskRequest request, User assignee) {
        this.circleId = circleId;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.assignee = assignee;
        title = request.title().trim();
        description = request.description();
        dueAt = request.dueAt();
        category = request.category();
        status = assignee == null ? TaskStatus.OPEN : TaskStatus.IN_PROGRESS;
    }

    public void complete(Instant completedAt, String photoKey) {
        status = TaskStatus.COMPLETED;
        this.completedAt = completedAt;
        this.photoKey = photoKey;
    }

    public UUID getId() { return id; }
    public UUID getCircleId() { return circleId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Instant getDueAt() { return dueAt; }
    public TaskCategory getCategory() { return category; }
    public TaskStatus getStatus() { return status; }
    public UUID getCreatedBy() { return createdBy; }
    public User getAssignee() { return assignee; }
    public String getPhotoKey() { return photoKey; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
}
