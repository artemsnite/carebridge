package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.TaskCategory;
import ru.mipt.carebridge.entity.TaskStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Задача по контракту (`Task`) */
public record TaskResponse(
        UUID id,
        String title,
        String description,
        TaskCategory category,
        LocalDate dueDate,
        TaskStatus status,
        UserRef assignee,
        UserRef assignedBy,
        Instant takenAt,
        Instant completedAt,
        String resultPhotoUrl,
        UserRef createdBy,
        Instant createdAt
) {
}
