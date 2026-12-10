package ru.mipt.carebridge.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationResponse(
        UUID id,
        UUID circleId,
        String type,
        String title,
        String body,
        UUID intakeId,
        UUID alertId,
        UUID eventId,
        UUID taskId,
        Instant createdAt,
        Instant readAt
) {}
