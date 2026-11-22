package ru.mipt.carebridge.intake;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Snapshot of the medication schedule; all times are local to the care recipient. */
public record MedicationPlan(
        UUID medicationId, UUID circleId, ZoneId zone,
        boolean asNeeded, List<LocalTime> times, Set<Integer> daysOfWeek,
        LocalDate startDate, LocalDate endDate, Instant createdAt
) { }
