package ru.mipt.carebridge.dto;

import ru.mipt.carebridge.entity.MedicationForm;
import ru.mipt.carebridge.entity.MealRelation;

import java.time.Instant;
import java.util.UUID;

public record MedicationResponse(
        UUID id,
        UUID circleId,
        String name,
        MedicationForm form,
        String dosage,
        String amount,
        MealRelation mealRelation,
        String note,
        String photoUrl,
        MedicationSchedule schedule,
        Instant createdAt,
        Instant nextIntakeAt
) {}
