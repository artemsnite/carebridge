package ru.mipt.carebridge.duty;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

public record DutyResponse(
        UUID id,
        UUID circleId,
        UUID userId,
        String userName,
        UUID createdBy,
        LocalTime startTime,
        LocalTime endTime,
        Set<DayOfWeek> daysOfWeek,
        LocalDate validFrom,
        LocalDate validUntil
) { }
