package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.mipt.carebridge.entity.TaskCategory;

import java.time.Instant;
import java.util.UUID;

public record TaskRequest(
        @NotBlank @Size(max = 150) String title,
        @Size(max = 1000) String description,
        Instant dueAt,
        @NotNull TaskCategory category,
        UUID assigneeId
) {
}
