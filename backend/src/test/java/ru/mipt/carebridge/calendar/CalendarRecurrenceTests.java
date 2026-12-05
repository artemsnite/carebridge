package ru.mipt.carebridge.calendar;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CalendarRecurrenceTests {
    private static final ZoneId ZONE = ZoneId.of("Europe/Amsterdam");

    @Test
    void everyTuesdayInRecipientTimeZone() {
        CalendarEventResponse event = event(
                "2026-03-24T08:00:00Z",
                "2026-03-24T09:00:00Z",
                new CalendarEventRequest.Recurrence(
                        CalendarEventRequest.Recurrence.Type.WEEKLY,
                        List.of(DayOfWeek.TUESDAY), null, null
                )
        );

        List<CalendarOccurrence> result = CalendarRecurrence.expand(
                event, ZONE,
                Instant.parse("2026-03-23T00:00:00Z"),
                Instant.parse("2026-04-15T00:00:00Z")
        );

        assertEquals(List.of(
                Instant.parse("2026-03-24T08:00:00Z"),
                Instant.parse("2026-03-31T07:00:00Z"),
                Instant.parse("2026-04-07T07:00:00Z"),
                Instant.parse("2026-04-14T07:00:00Z")
        ), result.stream().map(CalendarOccurrence::startAt).toList());
    }

    @Test
    void everyOtherDay() {
        CalendarEventResponse event = event(
                "2026-04-01T07:00:00Z",
                "2026-04-01T08:00:00Z",
                new CalendarEventRequest.Recurrence(
                        CalendarEventRequest.Recurrence.Type.INTERVAL,
                        null, 2, LocalDate.parse("2026-04-07")
                )
        );

        List<CalendarOccurrence> result = CalendarRecurrence.expand(
                event, ZONE,
                Instant.parse("2026-04-02T00:00:00Z"),
                Instant.parse("2026-04-09T00:00:00Z")
        );

        assertEquals(List.of(
                Instant.parse("2026-04-03T07:00:00Z"),
                Instant.parse("2026-04-05T07:00:00Z"),
                Instant.parse("2026-04-07T07:00:00Z")
        ), result.stream().map(CalendarOccurrence::startAt).toList());
    }

    @Test
    void nonRecurringEventOverlapsPeriod() {
        CalendarEventResponse event = event(
                "2026-04-01T07:00:00Z",
                "2026-04-01T08:00:00Z",
                null
        );
        List<CalendarOccurrence> result = CalendarRecurrence.expand(
                event, ZONE,
                Instant.parse("2026-04-01T07:30:00Z"),
                Instant.parse("2026-04-01T09:00:00Z")
        );
        assertEquals(1, result.size());
    }

    private CalendarEventResponse event(
            String start, String end, CalendarEventRequest.Recurrence recurrence
    ) {
        return new CalendarEventResponse(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                "Визит", CalendarEventRequest.Kind.VISIT,
                null, Instant.parse(start), Instant.parse(end), recurrence, List.of(),
                null, Instant.parse(start)
        );
    }
}
