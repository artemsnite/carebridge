package ru.mipt.carebridge.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FeedItem(
        String id,
        FeedItemType type,
        Instant occurredAt,
        UserRef actor,
        String title,
        String body,
        UUID intakeId,
        UUID entryId,
        UUID eventId,
        UUID taskId,
        UUID alertId
) {}
