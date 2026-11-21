package ru.mipt.carebridge.intake;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MarkIntakeRequest(
        @NotNull IntakeStatus status,
        @Size(max = 300) String note
) {
    public MarkIntakeRequest {
        if (status != null && status != IntakeStatus.TAKEN && status != IntakeStatus.SKIPPED) {
            throw new IllegalArgumentException("status must be TAKEN or SKIPPED");
        }
    }
}
