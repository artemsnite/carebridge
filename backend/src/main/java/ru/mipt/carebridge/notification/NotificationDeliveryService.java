package ru.mipt.carebridge.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Drains committed Telegram messages. Locked rows prevent competing workers from
 * delivering the same notification concurrently; failed calls retain PENDING
 * status so that the next scheduler run can retry them.
 */
@Service
public class NotificationDeliveryService {
    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryService.class);
    private static final int BATCH_SIZE = 50;

    private final JdbcTemplate jdbc;
    private final TelegramMessageSender telegramSender;

    public NotificationDeliveryService(JdbcTemplate jdbc, TelegramMessageSender telegramSender) {
        this.jdbc = jdbc;
        this.telegramSender = telegramSender;
    }

    @Scheduled(
            fixedDelayString = "${notifications.retry-delay-ms:30000}",
            initialDelayString = "${notifications.initial-delay-ms:30000}"
    )
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliverPending() {
        deliverBatch(null, BATCH_SIZE);
    }

    /** Fast path after commit: send only the newly queued notification, not old backlog. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliverOne(UUID notificationId) {
        deliverBatch(java.util.Objects.requireNonNull(notificationId, "notificationId"), 1);
    }

    private void deliverBatch(UUID notificationId, int limit) {
        List<PendingMessage> batch = jdbc.query("""
                SELECT n.id, n.title, n.body, n.attempts, tl.chat_id
                FROM notifications n
                LEFT JOIN telegram_links tl ON tl.user_id = n.recipient_id
                WHERE n.channel = 'TELEGRAM'
                  AND n.delivery_status = 'PENDING'
                  AND n.next_attempt_at <= now()
                  AND (?::uuid IS NULL OR n.id = ?)
                ORDER BY n.next_attempt_at, n.created_at, n.id
                LIMIT ?
                FOR UPDATE OF n SKIP LOCKED
                """, (rs, rowNum) -> new PendingMessage(
                rs.getObject("id", UUID.class),
                rs.getString("title"), rs.getString("body"),
                rs.getInt("attempts"), (Long) rs.getObject("chat_id")
        ), notificationId, notificationId, limit);

        for (PendingMessage pending : batch) {
            if (pending.chatId() == null) {
                // User unlinked between enqueue and delivery.
                jdbc.update("""
                        UPDATE notifications SET delivery_status = 'SKIPPED'
                        WHERE id = ?
                        """, pending.id());
                continue;
            }
            try {
                String message = pending.body() == null || pending.body().isBlank()
                        ? pending.title() : pending.title() + "\n\n" + pending.body();
                telegramSender.sendMessage(pending.chatId(), message);
                jdbc.update("""
                        UPDATE notifications
                        SET delivery_status = 'SENT', delivered_at = now(), attempts = attempts + 1
                        WHERE id = ?
                        """, pending.id());
            } catch (Exception ex) {
                int seconds = Math.min(300, 5 * (1 << Math.min(pending.attempts(), 6)));
                jdbc.update("""
                        UPDATE notifications
                        SET attempts = attempts + 1,
                            next_attempt_at = now() + (? * INTERVAL '1 second')
                        WHERE id = ?
                        """, seconds, pending.id());
                log.warn("Telegram delivery failed for notification {} (scheduled retry)", pending.id(), ex);
            }
        }
    }

    private record PendingMessage(UUID id, String title, String body, int attempts, Long chatId) {
    }
}
