package ru.mipt.carebridge.duty;

import ru.mipt.carebridge.dto.UserRef;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Правило дежурства по контракту (`Duty`) */
public record DutyResponse(
        UUID id,
        UserRef member,
        List<Integer> daysOfWeek,
        LocalDate startDate,
        LocalDate endDate,
        String startTime,
        String endTime,
        String note
) { }
