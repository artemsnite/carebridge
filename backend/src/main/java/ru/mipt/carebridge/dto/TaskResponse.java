package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.Task;
import ru.mipt.carebridge.entity.TaskCategory;
import ru.mipt.carebridge.entity.TaskStatus;

import java.time.Instant;
import java.util.UUID;

public record TaskResponse(
        UUID id,
        UUID circleId,
        String title,
        String description,
        Instant dueAt,
        TaskCategory category,
        TaskStatus status,
        UUID createdBy,
        UserRef assignee,
        String photoUrl,
        Instant createdAt,
        Instant completedAt
) {
    public static TaskResponse from(Task task, UserRef assignee, String photoUrl) {
        return new TaskResponse(task.getId(), task.getCircleId(), task.getTitle(), task.getDescription(),
                task.getDueAt(), task.getCategory(), task.getStatus(), task.getCreatedBy(),
                assignee, photoUrl, task.getCreatedAt(), task.getCompletedAt());
    }
}
