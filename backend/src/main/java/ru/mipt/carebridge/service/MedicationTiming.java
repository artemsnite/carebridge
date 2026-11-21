package ru.mipt.carebridge.service;

import ru.mipt.carebridge.dto.MedicationSchedule;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

public final class MedicationTiming {
    private MedicationTiming() {}

    public static List<Instant> occurrencesOn(MedicationSchedule schedule, LocalDate date, ZoneId recipientZone) {
        if (schedule.asNeeded() || date.isBefore(schedule.startDate())
                || (schedule.endDate() != null && date.isAfter(schedule.endDate()))) {
            return List.of();
        }
        if (!schedule.daysOfWeek().isEmpty() && !schedule.daysOfWeek().contains(date.getDayOfWeek().getValue())) {
            return List.of();
        }
        // atZone moves a missing time forward by the DST gap and uses the earlier
        // offset for a repeated time, so there is one occurrence per scheduled time.
        return schedule.times().stream()
                .map(time -> date.atTime(LocalTime.parse(time)).atZone(recipientZone))
                .filter(time -> time.toLocalDate().equals(date))
                .map(time -> time.toInstant())
                .distinct()
                .sorted()
                .toList();
    }

    public static Optional<Instant> next(MedicationSchedule schedule, ZoneId recipientZone, Instant now) {
        LocalDate today = now.atZone(recipientZone).toLocalDate();
        LocalDate firstDate = today.isBefore(schedule.startDate()) ? schedule.startDate() : today;
        // Include the same weekday next week, even if today's time has passed.
        return IntStream.rangeClosed(0, 7)
                .mapToObj(firstDate::plusDays)
                .flatMap(date -> occurrencesOn(schedule, date, recipientZone).stream())
                .filter(time -> !time.isBefore(now))
                .min(Comparator.naturalOrder());
    }
}
