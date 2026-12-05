package ru.mipt.carebridge.notification;

public interface TelegramMessageSender {
    void sendMessage(Long chatId, String text);
}
