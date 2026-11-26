package ru.mipt.carebridge.intake;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record IntakeResponse(
        UUID id,
        UUID medicationId,
        String medicationName,
        String dosage,
        String amount,
        String mealRelation,
        Instant scheduledAt,
        String localTime,
        IntakeStatus status,
        UserRef markedBy,
        Instant markedAt,
        String note,
        List<EscalationStep> escalation
) {
    public record UserRef(UUID id, String name) { }
    public record EscalationStep(int wave, Instant at, boolean done, List<UserRef> recipients) { }
}
