package ru.mipt.carebridge.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import ru.mipt.carebridge.notification.TelegramMessageSender;

@Component
public class TelegramLinkedEventListener {
    private final TelegramMessageSender telegramSender;

    public TelegramLinkedEventListener(TelegramMessageSender telegramSender) {
        this.telegramSender = telegramSender;
    }

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(TelegramLinkedEventListener.class);

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleTelegramLinked(TelegramLinkedEvent event) {
        try {
            telegramSender.sendMessage(
                    event.chatId(),
                    "Telegram привязан"
            );
        } catch (Exception exception) {
            log.error("Не удалось отправить подтверждение привязки Telegram");
        }
    }


}