package ru.mipt.carebridge.entity;

import jakarta.persistence.*;
import ru.mipt.carebridge.dto.TaskRequest;

import java.time.Instant;
import java.time.LocalDate;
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

    @Column(length = 2000)
    private String description;

    /** Срок — день в поясе подопечного */
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TaskCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TaskStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    /** Кто назначил исполнителя; у взятой «Беру на себя» — сам исполнитель */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private User assignedBy;

    @Column(length = 500)
    private String photoKey;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant takenAt;

    private Instant completedAt;

    protected Task() {}

    public Task(UUID circleId, User createdBy, Instant createdAt, TaskRequest request) {
        this.circleId = circleId;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.status = TaskStatus.OPEN;
        update(request);
    }

    /** Название, описание, категория и срок; исполнителя меняет assign */
    public void update(TaskRequest request) {
        title = request.title().trim();
        description = request.description();
        category = request.category();
        dueDate = request.dueDate();
    }

    /** Назначить исполнителя (задача «В работе») или снять его (null — снова открыта) */
    public void assign(User assignee, User by, Instant now) {
        this.assignee = assignee;
        this.assignedBy = assignee == null ? null : by;
        this.takenAt = assignee == null ? null : now;
        this.status = assignee == null ? TaskStatus.OPEN : TaskStatus.IN_PROGRESS;
        if (assignee == null) {
            photoKey = null;
        }
    }

    public void attachPhoto(String photoKey) {
        this.photoKey = photoKey;
    }

    public void complete(Instant completedAt) {
        status = TaskStatus.DONE;
        this.completedAt = completedAt;
    }

    public UUID getId() { return id; }
    public UUID getCircleId() { return circleId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public LocalDate getDueDate() { return dueDate; }
    public TaskCategory getCategory() { return category; }
    public TaskStatus getStatus() { return status; }
    public User getCreatedBy() { return createdBy; }
    public User getAssignee() { return assignee; }
    public User getAssignedBy() { return assignedBy; }
    public String getPhotoKey() { return photoKey; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getTakenAt() { return takenAt; }
    public Instant getCompletedAt() { return completedAt; }
}
