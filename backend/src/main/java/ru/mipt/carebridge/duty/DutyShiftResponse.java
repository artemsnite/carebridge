package ru.mipt.carebridge.duty;

import ru.mipt.carebridge.dto.UserRef;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Дежурство в конкретный день (`DutyShift`): для календаря и сводки «С ней Нина до 18:00» */
public record DutyShiftResponse(
        UUID dutyId,
        UserRef member,
        LocalDate date,
        Instant startsAt,
        Instant endsAt,
        String localStart,
        String localEnd
) { }
