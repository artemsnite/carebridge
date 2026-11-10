package ru.mipt.carebridge.event;

public record InvitationCreatedEvent(
        String email,
        String circleName,
        String inviterName,
        String inviteUrl
) {
}