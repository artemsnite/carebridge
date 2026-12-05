package ru.mipt.carebridge.duty;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

public record DutyRequest(
        @NotNull UUID userId,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        @NotEmpty Set<DayOfWeek> daysOfWeek,
        @NotNull LocalDate validFrom,
        LocalDate validUntil
) { }
