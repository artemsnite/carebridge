package ru.mipt.carebridge.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.mipt.carebridge.entity.MedicationForm;
import ru.mipt.carebridge.entity.MealRelation;

public record MedicationRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull MedicationForm form,
        @NotBlank @Size(max = 50) String dosage,
        @Size(max = 50) String amount,
        @NotNull MealRelation mealRelation,
        @Size(max = 500) String note,
        @NotNull @Valid MedicationSchedule schedule
) {}
