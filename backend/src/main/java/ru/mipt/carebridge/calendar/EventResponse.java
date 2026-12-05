package ru.mipt.carebridge.calendar;

import ru.mipt.carebridge.dto.UserRef;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Событие по контракту (`Event`) */
public record EventResponse(
        UUID id,
        CalendarEventRequest.Kind kind,
        String title,
        LocalDate date,
        String startTime,
        String endTime,
        String location,
        String note,
        List<UserRef> participants,
        RecurrenceDto recurrence,
        UserRef createdBy,
        Instant createdAt
) {}
