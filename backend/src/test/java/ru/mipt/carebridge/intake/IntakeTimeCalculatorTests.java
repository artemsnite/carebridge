package ru.mipt.carebridge.intake;

import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IntakeTimeCalculatorTests {
    private final IntakeTimeCalculator calculator = new IntakeTimeCalculator();

    private MedicationPlan plan(String zone, boolean asNeeded, String time, Set<Integer> days) {
        return new MedicationPlan(UUID.randomUUID(), UUID.randomUUID(), ZoneId.of(zone),
                asNeeded, List.of(LocalTime.parse(time)), days,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), Instant.EPOCH);
    }

    @Test
    void asNeededNeverMaterializesAutomaticReminders() {
        MedicationPlan plan = plan("Europe/Moscow", true, "13:00", Set.of());
        assertTrue(calculator.occurrences(plan,
                Instant.parse("2026-11-21T00:00:00Z"),
                Instant.parse("2026-11-23T00:00:00Z")).isEmpty());
    }

    @Test
    void weekdayAndCareRecipientTimeZoneDetermineOccurrence() {
        // 2026-11-23 is Monday. 13:00 in Moscow is 10:00 UTC.
        MedicationPlan plan = plan("Europe/Moscow", false, "13:00", Set.of(1));
        assertEquals(List.of(Instant.parse("2026-11-23T10:00:00Z")),
                calculator.occurrences(plan,
                        Instant.parse("2026-11-23T00:00:00Z"),
                        Instant.parse("2026-11-24T00:00:00Z")));
    }

    @Test
    void springDstGapResolvesNonexistentLocalTime() {
        MedicationPlan plan = plan("Europe/Berlin", false, "02:30", Set.of());
        // On 2026-03-29 02:30 local does not exist; Java shifts to 03:30 CEST.
        assertEquals(List.of(Instant.parse("2026-03-29T01:30:00Z")),
                calculator.occurrences(plan,
                        Instant.parse("2026-03-29T00:00:00Z"),
                        Instant.parse("2026-03-29T23:00:00Z")));
    }

    @Test
    void autumnDstOverlapMakesExactlyOneIntake() {
        MedicationPlan plan = plan("Europe/Berlin", false, "02:30", Set.of());
        // Chooses the earlier offset (CEST) once, not two notifications.
        assertEquals(List.of(Instant.parse("2026-10-25T00:30:00Z")),
                calculator.occurrences(plan,
                        Instant.parse("2026-10-25T00:00:00Z"),
                        Instant.parse("2026-10-25T23:00:00Z")));
    }

    @Test
    void doesNotCreateOutsideCourse() {
        MedicationPlan plan = new MedicationPlan(UUID.randomUUID(), UUID.randomUUID(),
                ZoneId.of("UTC"), false, List.of(LocalTime.NOON), Set.of(),
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 20), Instant.EPOCH);
        assertTrue(calculator.occurrences(plan,
                Instant.parse("2026-11-21T00:00:00Z"),
                Instant.parse("2026-11-22T00:00:00Z")).isEmpty());
    }
}
