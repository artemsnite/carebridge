package ru.mipt.carebridge.notification;

/** Event types from the notification-center OpenAPI contract (0.4.0). */
public enum NotificationType {
    INTAKE_REMINDER,
    INTAKE_ESCALATION,
    SOS_ALERT,
    SOS_RESPONSE,
    SOS_RESOLVED,
    MEMBER_JOINED
}
