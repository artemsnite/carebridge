package ru.mipt.carebridge.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.mipt.carebridge.push.PushDeliveryService;

import java.util.UUID;

@Service
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private static final String INSERT = """
            INSERT INTO notifications (
                id, event_key, circle_id, recipient_id, channel, type,
                title, body, intake_id, alert_id, event_id, task_id, delivery_status, delivered_at
            )
            SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, %s
            %s
            ON CONFLICT (event_key, recipient_id, channel) DO NOTHING
            """;

    private final JdbcTemplate jdbc;
    private final NotificationDeliveryService deliveryService;
    private final PushDeliveryService pushDeliveryService;
    private final boolean pushEnabled;

    @Autowired
    public NotificationDispatcher(JdbcTemplate jdbc, NotificationDeliveryService deliveryService,
                                  PushDeliveryService pushDeliveryService,
                                  @Value("${push.vapid.public-key:}") String vapidPublicKey,
                                  @Value("${push.vapid.private-key:}") String vapidPrivateKey) {
        this.jdbc = jdbc;
        this.deliveryService = deliveryService;
        this.pushDeliveryService = pushDeliveryService;
        this.pushEnabled = !vapidPublicKey.isBlank() && !vapidPrivateKey.isBlank();
    }

    public NotificationDispatcher(JdbcTemplate jdbc, NotificationDeliveryService deliveryService) {
        this.jdbc = jdbc;
        this.deliveryService = deliveryService;
        this.pushDeliveryService = null;
        this.pushEnabled = false;
    }

    @Transactional
    public void dispatch(NotificationEvent event) {
        UUID appId = insert(event, "APP", "SENT", "now()", "");
        if (appId == null) {
            return;
        }

        UUID telegramId = insert(event, "TELEGRAM", "PENDING", "NULL",
                "WHERE EXISTS (SELECT 1 FROM telegram_links WHERE user_id = ?)");
        UUID pushId = pushEnabled ? insert(event, "PUSH", "PENDING", "NULL",
                "WHERE EXISTS (SELECT 1 FROM push_subscriptions WHERE user_id = ?)") : null;
        if (telegramId != null || pushId != null) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    if (telegramId != null) {
                        try {
                            deliveryService.deliverOne(telegramId);
                        } catch (Exception ex) {
                            log.warn("Immediate Telegram delivery failed; retry worker will pick it up", ex);
                        }
                    }
                    if (pushId != null) {
                        try {
                            pushDeliveryService.deliverOne(pushId);
                        } catch (Exception ex) {
                            log.warn("Immediate Push delivery failed; retry worker will pick it up", ex);
                        }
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
                event.intakeId(), event.alertId(), event.eventId(), event.taskId(), status
        };
        if (!"APP".equals(channel)) {
            Object[] telegramArgs = java.util.Arrays.copyOf(args, args.length + 1);
            telegramArgs[args.length] = event.recipientId();
            return jdbc.update(sql, telegramArgs) == 1 ? id : null;
        }
        return jdbc.update(sql, args) == 1 ? id : null;
    }
}
