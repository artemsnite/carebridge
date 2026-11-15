package ru.mipt.carebridge.event;

import java.util.UUID;

public record TelegramLinkedEvent(UUID userId, Long chatId) {
}