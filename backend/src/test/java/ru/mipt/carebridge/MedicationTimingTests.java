package ru.mipt.carebridge;

import org.junit.jupiter.api.Test;
import ru.mipt.carebridge.dto.MedicationSchedule;
import ru.mipt.carebridge.service.MedicationTiming;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MedicationTimingTests {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

    @Test
    void keepsLocalTimeWhileUtcOffsetChanges() {
        var schedule = new MedicationSchedule(false, List.of("08:00"), List.of(),
                LocalDate.parse("2026-03-28"), LocalDate.parse("2026-03-29"));

        assertThat(MedicationTiming.occurrencesOn(schedule, schedule.startDate(), BERLIN))
                .containsExactly(Instant.parse("2026-03-28T07:00:00Z"));
        assertThat(MedicationTiming.occurrencesOn(schedule, schedule.endDate(), BERLIN))
                .containsExactly(Instant.parse("2026-03-29T06:00:00Z"));
        assertThat(MedicationTiming.occurrencesOn(schedule, schedule.endDate().plusDays(1), BERLIN))
                .isEmpty();
    }

    @Test
    void movesMissingTimeForwardAndUsesEarlierOffsetForRepeatedTime() {
        var schedule = new MedicationSchedule(false, List.of("02:30"), List.of(7),
                LocalDate.parse("2026-01-01"), null);

        assertThat(MedicationTiming.occurrencesOn(schedule, LocalDate.parse("2026-03-29"), BERLIN))
                .containsExactly(Instant.parse("2026-03-29T01:30:00Z"));
        assertThat(MedicationTiming.occurrencesOn(schedule, LocalDate.parse("2026-10-25"), BERLIN))
                .containsExactly(Instant.parse("2026-10-25T00:30:00Z"));
    }

    @Test
    void relativeSeesTheSameOccurrenceOnThePreviousDayInTheirZone() {
        var schedule = new MedicationSchedule(false, List.of("07:00"), List.of(7),
                LocalDate.parse("2026-03-23"), null);

        var next = MedicationTiming.next(schedule, BERLIN, Instant.parse("2026-03-28T00:00:00Z"));

        assertThat(next).contains(Instant.parse("2026-03-29T05:00:00Z"));
        assertThat(next.map(instant -> instant.atZone(ZoneId.of("America/Los_Angeles"))))
                .contains(ZonedDateTime.parse("2026-03-28T22:00:00-07:00[America/Los_Angeles]"));
    }

    @Test
    void asNeededHasNoUpcomingOccurrences() {
        var schedule = new MedicationSchedule(true, List.of(), List.of(), LocalDate.parse("2026-03-01"), null);

        assertThat(MedicationTiming.next(schedule, BERLIN, Instant.parse("2026-03-28T00:00:00Z"))).isEmpty();
    }
}
