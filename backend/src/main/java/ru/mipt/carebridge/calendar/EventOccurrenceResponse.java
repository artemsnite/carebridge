package ru.mipt.carebridge.calendar;

import ru.mipt.carebridge.dto.UserRef;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Один день события или серии за период (`EventOccurrence`): для недели, месяца и «Сегодня» */
public record EventOccurrenceResponse(
        UUID eventId,
        CalendarEventRequest.Kind kind,
        String title,
        LocalDate date,
        Instant startsAt,
        Instant endsAt,
        String localStart,
        String localEnd,
        String location,
        String note,
        List<UserRef> participants,
        boolean recurring,
        UserRef createdBy
) {}
