package ru.mipt.carebridge.calendar;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** Повторение события в контракте: по дням недели (1 — понедельник … 7 — воскресенье) или каждые N дней */
public record RecurrenceDto(
        @NotNull Kind kind,
        @Size(min = 1, max = 7) List<@Min(1) @Max(7) Integer> daysOfWeek,
        @Min(1) @Max(30) Integer intervalDays,
        LocalDate until
) {
    public enum Kind {
        WEEKLY, EVERY_N_DAYS
    }
}
