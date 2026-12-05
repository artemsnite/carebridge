package ru.mipt.carebridge.calendar;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public final class CalendarRecurrence {
    private CalendarRecurrence() {
    }

    public static List<CalendarOccurrence> expand(
            CalendarEventResponse event, ZoneId zone, Instant from, Instant to
    ) {
        if (!to.isAfter(from)) {
            throw new IllegalArgumentException("Период должен быть положительным");
        }

        LocalDateTime initial = LocalDateTime.ofInstant(event.startAt(), zone);
        LocalDateTime initialEnd = LocalDateTime.ofInstant(event.endAt(), zone);
        Duration wallDuration = Duration.between(initial, initialEnd);
        if (wallDuration.isNegative() || wallDuration.isZero()) {
            wallDuration = Duration.between(event.startAt(), event.endAt());
        }

        if (event.recurrence() == null) {
            return overlaps(event.startAt(), event.endAt(), from, to)
                    ? List.of(occurrence(event, event.startAt(), event.endAt()))
                    : List.of();
        }

        LocalDate lower = LocalDateTime.ofInstant(from, zone).toLocalDate()
                .minusDays(Math.min(30, Math.max(2, (wallDuration.toDays() + 2))));
        LocalDate first = initial.toLocalDate();
        if (lower.isBefore(first)) {
            lower = first;
        }
        LocalDate upper = LocalDateTime.ofInstant(to, zone).toLocalDate().plusDays(1);
        if (event.recurrence().until() != null && upper.isAfter(event.recurrence().until())) {
            upper = event.recurrence().until();
        }

        List<CalendarOccurrence> result = new ArrayList<>();
        for (LocalDate day = lower; !day.isAfter(upper); day = day.plusDays(1)) {
            boolean matches = switch (event.recurrence().type()) {
                case WEEKLY -> event.recurrence().daysOfWeek().contains(day.getDayOfWeek());
                case INTERVAL -> java.time.temporal.ChronoUnit.DAYS.between(first, day)
                        % event.recurrence().intervalDays() == 0;
            };
            if (!matches) {
                continue;
            }

            LocalDateTime localStart = LocalDateTime.of(day, initial.toLocalTime());
            Instant start = localStart.atZone(zone).toInstant();
            Instant end = localStart.plus(wallDuration).atZone(zone).toInstant();
            if (overlaps(start, end, from, to)) {
                result.add(occurrence(event, start, end));
            }
        }
        return result;
    }

    /** Попадает ли событие в период; событие без длительности — если его начало внутри периода */
    private static boolean overlaps(Instant start, Instant end, Instant from, Instant to) {
        return start.isBefore(to) && (end.isAfter(from) || !start.isBefore(from));
    }

    private static CalendarOccurrence occurrence(
            CalendarEventResponse event, Instant start, Instant end
    ) {
        return new CalendarOccurrence(
                event.id(), event.circleId(), event.createdBy(),
                event.title(), event.kind(), event.description(),
                start, end, event.participantIds(), event.location(), event.recurrence() != null
        );
    }
}
