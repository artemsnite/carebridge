package ru.mipt.carebridge.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

/**
 * Writes both channels into a single table. PostgreSQL's uniqueness constraint
 * (rather than a read-before-write check) makes duplicate/concurrent scheduling
 * safe. Telegram delivery happens only after the rows are committed.
 */
@Service
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private static final String INSERT = """
            INSERT INTO notifications (
                id, event_key, circle_id, recipient_id, channel, type,
                title, body, intake_id, alert_id, delivery_status, delivered_at
            )
            SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, %s
            %s
            ON CONFLICT (event_key, recipient_id, channel) DO NOTHING
            """;

    private final JdbcTemplate jdbc;
    private final NotificationDeliveryService deliveryService;

    public NotificationDispatcher(JdbcTemplate jdbc, NotificationDeliveryService deliveryService) {
        this.jdbc = jdbc;
        this.deliveryService = deliveryService;
    }

    @Transactional
    public void dispatch(NotificationEvent event) {
        // An in-app notification is available as soon as the transaction commits.
        UUID appId = insert(event, "APP", "SENT", "now()", "");
        if (appId == null) {
            // An old event replayed after Telegram linking must not send late.
            return;
        }

        // Do not enqueue Telegram for users who have not linked their account.
        UUID telegramId = insert(event, "TELEGRAM", "PENDING", "NULL",
                "WHERE EXISTS (SELECT 1 FROM telegram_links WHERE user_id = ?)");
        if (telegramId != null) {
            // A caller may have an outer transaction: never call Telegram before commit.
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        deliveryService.deliverOne(telegramId);
                    } catch (Exception ex) {
                        // The committed PENDING row will be processed by the retry worker.
                        log.warn("Immediate Telegram delivery failed; retry worker will pick it up", ex);
                    }
                }
            });
        }
    }

    private UUID insert(NotificationEvent event, String channel, String status,
                        String deliveredAtSql, String filter) {
        String sql = INSERT.formatted(deliveredAtSql, filter);
        UUID id = UUID.randomUUID();
        Object[] args = {
                id, event.eventKey(), event.circleId(), event.recipientId(),
                channel, event.type().name(), event.title(), event.body(),
                event.intakeId(), event.alertId(), status
        };
        if ("TELEGRAM".equals(channel)) {
            Object[] telegramArgs = java.util.Arrays.copyOf(args, args.length + 1);
            telegramArgs[args.length] = event.recipientId();
            return jdbc.update(sql, telegramArgs) == 1 ? id : null;
        }
        return jdbc.update(sql, args) == 1 ? id : null;
    }
}
