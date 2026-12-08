package ru.mipt.carebridge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.mipt.carebridge.entity.TaskCategory;

import java.time.LocalDate;
import java.util.UUID;

/** Задача по контракту: срок — день в поясе подопечного; assigneeId учитывается только при создании */
public record TaskRequest(
        @NotBlank @Size(max = 120) String title,
        @Size(max = 2000) String description,
        @NotNull TaskCategory category,
        LocalDate dueDate,
        UUID assigneeId
) {
}
