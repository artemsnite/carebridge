package ru.mipt.carebridge.push;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PushDeliveryService {
    private static final Logger log = LoggerFactory.getLogger(PushDeliveryService.class);
    private final JdbcTemplate jdbc;
    private final WebPushSender sender;
    private final ObjectMapper json;

    public PushDeliveryService(JdbcTemplate jdbc, WebPushSender sender, ObjectMapper json) {
        this.jdbc = jdbc;
        this.sender = sender;
        this.json = json;
    }

    @Scheduled(fixedDelayString = "${push.retry-delay-ms:30000}",
            initialDelayString = "${push.initial-delay-ms:30000}")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliverPending() {
        deliver(null, 30);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliverOne(UUID notificationId) {
        deliver(notificationId, 1);
    }

    private void deliver(UUID notificationId, int limit) {
        List<Pending> pending = jdbc.query("""
                SELECT n.id, n.recipient_id, n.title, n.body, n.attempts, n.event_key, n.type, n.circle_id,
                       n.intake_id, n.alert_id, n.event_id, n.task_id
                FROM notifications n
                WHERE n.channel = 'PUSH' AND n.delivery_status = 'PENDING'
                  AND n.next_attempt_at <= now()
                  AND (?::uuid IS NULL OR n.id = ?)
                ORDER BY n.next_attempt_at, n.created_at
                LIMIT ? FOR UPDATE OF n SKIP LOCKED
                """, (rs, row) -> new Pending(
                rs.getObject("id", UUID.class), rs.getObject("recipient_id", UUID.class),
                rs.getString("title"), rs.getString("body"), rs.getInt("attempts"),
                rs.getString("event_key"), rs.getString("type"), rs.getObject("circle_id", UUID.class),
                rs.getObject("intake_id", UUID.class), rs.getObject("alert_id", UUID.class),
                rs.getObject("event_id", UUID.class), rs.getObject("task_id", UUID.class)
        ), notificationId, notificationId, limit);

        for (Pending item : pending) {
            List<Subscription> subscriptions = jdbc.query("""
                    SELECT s.id, s.endpoint, s.p256dh, s.auth
                    FROM push_subscriptions s
                    WHERE s.user_id = ?
                      AND NOT EXISTS (SELECT 1 FROM push_delivery_receipts r
                                      WHERE r.subscription_id = s.id AND r.notification_id = ?)
                    """, (rs, row) -> new Subscription(rs.getObject("id", UUID.class),
                    rs.getString("endpoint"), rs.getString("p256dh"), rs.getString("auth")),
                    item.recipientId(), item.id());
            boolean retry = false;
            String text = payload(item);
            for (Subscription subscription : subscriptions) {
                try {
                    int status = sender.send(subscription.endpoint(), subscription.p256dh(), subscription.auth(), text);
                    if (status == 404 || status == 410) {
                        jdbc.update("DELETE FROM push_subscriptions WHERE id = ?", subscription.id());
                    } else if (status >= 200 && status < 300) {
                        jdbc.update("""
                                INSERT INTO push_delivery_receipts (notification_id, subscription_id)
                                VALUES (?, ?) ON CONFLICT DO NOTHING
                                """, item.id(), subscription.id());
                    } else {
                        retry = true;
                        log.warn("Push delivery returned {} for notification {}", status, item.id());
                    }
                } catch (Exception ex) {
                    retry = true;
                    log.warn("Push delivery failed for notification {}", item.id(), ex);
                }
            }
            if (retry) {
                int seconds = Math.min(300, 5 * (1 << Math.min(item.attempts(), 6)));
                jdbc.update("""
                        UPDATE notifications SET attempts = attempts + 1,
                            next_attempt_at = now() + (? * INTERVAL '1 second')
                        WHERE id = ?
                        """, seconds, item.id());
            } else {
                jdbc.update("""
                        UPDATE notifications SET delivery_status = 'SENT', delivered_at = now(),
                            attempts = attempts + 1 WHERE id = ?
                        """, item.id());
            }
        }
    }

    /** Тело push по контракту (`PushPayload`): service worker берёт отсюда заголовок, текст, адрес и тег */
    String payload(Pending item) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", item.title());
        if (item.body() != null && !item.body().isBlank()) {
            body.put("body", item.body());
        }
        body.put("url", url(item));
        body.put("tag", item.eventKey());
        body.put("type", item.type());
        try {
            return json.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Куда вести по нажатию — те же экраны, что у центра уведомлений */
    static String url(Pending item) {
        String circle = "/circles/" + item.circleId();
        return switch (item.type()) {
            case "INTAKE_REMINDER", "INTAKE_ESCALATION" ->
                    item.intakeId() == null ? circle + "/today" : circle + "/today?intake=" + item.intakeId();
            case "SOS_ALERT", "SOS_RESPONSE", "SOS_RESOLVED" ->
                    item.alertId() == null ? circle + "/today" : circle + "/today?alert=" + item.alertId();
            case "EVENT_REMINDER" -> item.eventId() == null ? circle + "/calendar" : circle + "/calendar/" + item.eventId();
            case "TASK_ASSIGNED" -> item.taskId() == null ? circle + "/tasks" : circle + "/tasks/" + item.taskId();
            case "MEMBER_JOINED" -> circle + "/settings";
            default -> circle + "/today";
        };
    }

    record Pending(UUID id, UUID recipientId, String title, String body, int attempts, String eventKey,
                   String type, UUID circleId, UUID intakeId, UUID alertId, UUID eventId, UUID taskId) {}
    private record Subscription(UUID id, String endpoint, String p256dh, String auth) {}
}
