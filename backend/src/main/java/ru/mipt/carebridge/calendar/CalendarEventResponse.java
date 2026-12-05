package ru.mipt.carebridge.calendar;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CalendarEventResponse(
        UUID id,
        UUID circleId,
        UUID createdBy,
        String title,
        CalendarEventRequest.Kind kind,
        String description,
        Instant startAt,
        Instant endAt,
        CalendarEventRequest.Recurrence recurrence,
        List<UUID> participantIds,
        String location,
        Instant createdAt
) {
}
