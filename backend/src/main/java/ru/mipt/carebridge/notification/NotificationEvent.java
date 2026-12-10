package ru.mipt.carebridge.notification;

import java.util.Objects;
import java.util.UUID;

public record NotificationEvent(
        String eventKey,
        UUID circleId,
        UUID recipientId,
        NotificationType type,
        String title,
        String body,
        UUID intakeId,
        UUID alertId,
        UUID eventId,
        UUID taskId
) {
    /** Уведомление о приёме или тревоге: без ссылки на событие и задачу */
    public NotificationEvent(String eventKey, UUID circleId, UUID recipientId, NotificationType type,
                             String title, String body, UUID intakeId, UUID alertId) {
        this(eventKey, circleId, recipientId, type, title, body, intakeId, alertId, null, null);
    }

    public NotificationEvent {
        Objects.requireNonNull(eventKey, "eventKey");
        Objects.requireNonNull(circleId, "circleId");
        Objects.requireNonNull(recipientId, "recipientId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(title, "title");
        if (eventKey.isBlank() || eventKey.length() > 200) {
            throw new IllegalArgumentException("eventKey must have 1..200 characters");
        }
        if (title.isBlank() || title.length() > 255) {
            throw new IllegalArgumentException("title must have 1..255 characters");
        }
    }
}
