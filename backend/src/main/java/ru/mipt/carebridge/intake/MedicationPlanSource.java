package ru.mipt.carebridge.intake;

import java.util.List;

/** Boundary to MED-01–03's schema. Keep schema interpretation in one adapter. */
public interface MedicationPlanSource {
    List<MedicationPlan> activeSchedules();
}
