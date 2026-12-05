package ru.mipt.carebridge.intake;

import java.util.List;

public interface MedicationPlanSource {
    List<MedicationPlan> activeSchedules();
}
