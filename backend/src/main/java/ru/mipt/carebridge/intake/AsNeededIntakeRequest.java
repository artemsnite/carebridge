package ru.mipt.carebridge.intake;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record AsNeededIntakeRequest(
        @NotNull UUID medicationId,
        Instant takenAt,
        @Size(max = 300) String note
) { }
