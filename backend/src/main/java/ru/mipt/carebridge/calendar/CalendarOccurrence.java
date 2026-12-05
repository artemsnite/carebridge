package ru.mipt.carebridge.calendar;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CalendarOccurrence(
        UUID id,
        UUID circleId,
        UUID createdBy,
        String title,
        CalendarEventRequest.Kind kind,
        String description,
        Instant startAt,
        Instant endAt,
        List<UUID> participantIds,
        String location,
        boolean recurring
) {
}
