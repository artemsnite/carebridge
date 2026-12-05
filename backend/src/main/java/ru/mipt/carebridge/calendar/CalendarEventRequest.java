package ru.mipt.carebridge.calendar;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.DayOfWeek;
import java.util.List;
import java.util.UUID;

public record CalendarEventRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull Kind kind,
        @Size(max = 1000) String description,
        @NotNull Instant startAt,
        @NotNull Instant endAt,
        @Valid Recurrence recurrence,
        List<UUID> participantIds
) {
    public enum Kind {
        RELATIVE_VISIT, CAREGIVER_VISIT, DOCTOR_APPOINTMENT, HOME_DOCTOR, EXAMINATION
    }

    public record Recurrence(
            @NotNull Type type,
            List<DayOfWeek> daysOfWeek,
            Integer intervalDays,
            LocalDate until
    ) {
        public enum Type {
            WEEKLY, INTERVAL
        }
    }
}
