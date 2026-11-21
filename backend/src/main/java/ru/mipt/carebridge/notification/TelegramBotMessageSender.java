package ru.mipt.carebridge.notification;

import org.springframework.stereotype.Component;
import ru.mipt.carebridge.service.TelegramBotClient;

@Component
public class TelegramBotMessageSender implements TelegramMessageSender {

    private final TelegramBotClient telegramBotClient;

    public TelegramBotMessageSender(TelegramBotClient telegramBotClient) {
        this.telegramBotClient = telegramBotClient;
    }

    @Override
    public void sendMessage(Long chatId, String text) {
        telegramBotClient.sendMessage(chatId, text);
    }
}
