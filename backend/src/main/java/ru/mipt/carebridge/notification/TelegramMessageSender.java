package ru.mipt.carebridge.notification;

/** Boundary for the sprint-3 bot endpoint; tests can replace it with a spy/stub. */
public interface TelegramMessageSender {
    void sendMessage(Long chatId, String text);
}
