package ru.mipt.carebridge.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.entity.SosAlert;
import ru.mipt.carebridge.notification.NotificationDispatcher;
import ru.mipt.carebridge.notification.NotificationEvent;
import ru.mipt.carebridge.notification.NotificationType;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SosDispatchService {

    private final JdbcTemplate jdbc;
    private final NotificationDispatcher notifications;
    private final long repeatDelayMs;

    public SosDispatchService(
            JdbcTemplate jdbc,
            NotificationDispatcher notifications,
            @Value("${sos.repeat.delay-ms:180000}") long repeatDelayMs
    ) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.repeatDelayMs = repeatDelayMs;
    }

    @Transactional
    public void sendInitial(SosAlert alert) {
        sendWave(alert.getId(), alert.getCircleId(), alert.getCreatedBy(), false);
    }

    @Scheduled(
            fixedDelayString = "${sos.repeat.poll-ms:5000}",
            initialDelayString = "${sos.repeat.initial-delay-ms:5000}"
    )
    @Transactional
    public void dispatchDueRepeats() {
        processDue(Instant.now());
    }

    @Transactional
    public int processDue(Instant now) {
        List<Alert> due = jdbc.query("""
                SELECT a.id, a.circle_id, a.created_by
                FROM sos_alerts a
                WHERE a.status = 'ACTIVE'
                  AND a.repeat_notified_at IS NULL
                  AND a.created_at <= ?
                  AND NOT EXISTS (
                      SELECT 1 FROM sos_responses r
                      WHERE r.alert_id = a.id AND r.kind = 'GOING'
                  )
                ORDER BY a.created_at, a.id
                LIMIT 50
                FOR UPDATE OF a SKIP LOCKED
                """, (rs, rowNum) -> new Alert(
                rs.getObject("id", UUID.class),
                rs.getObject("circle_id", UUID.class),
                rs.getObject("created_by", UUID.class)
        ), Timestamp.from(now.minusMillis(repeatDelayMs)));

        for (Alert alert : due) {
            sendWave(alert.id(), alert.circleId(), alert.createdBy(), true);
            jdbc.update("""
                    UPDATE sos_alerts SET repeat_notified_at = ? WHERE id = ?
                    """, Timestamp.from(now), alert.id());
        }
        return due.size();
    }

    @Transactional
    public void skipPendingRepeat(UUID alertId) {
        jdbc.update("""
                UPDATE notifications SET delivery_status = 'SKIPPED'
                WHERE alert_id = ?
                  AND event_key = ?
                  AND channel = 'TELEGRAM'
                  AND delivery_status = 'PENDING'
                """, alertId, "sos:" + alertId + ":repeat");
    }

    private void sendWave(UUID alertId, UUID circleId, UUID authorId, boolean repeat) {
        CircleInfo circle = jdbc.queryForObject("""
                SELECT care_recipient_name, address FROM circles WHERE id = ?
                """, (rs, rowNum) -> new CircleInfo(
                rs.getString("care_recipient_name"), rs.getString("address")
        ), circleId);

        if (circle == null) {
            throw new IllegalStateException("Круг не найден");
        }

        String title = repeat
                ? "Напоминание: сигнал SOS"
                : "Сигнал SOS: " + circle.careRecipientName();
        String address = circle.address() == null || circle.address().isBlank()
                ? "не указан" : circle.address();
        String body = (repeat ? "На сигнал SOS пока никто не ответил «Еду». " : "Нужна помощь. ")
                + "Адрес: " + address;
        String key = "sos:" + alertId + (repeat ? ":repeat" : ":initial");

        List<UUID> recipients = jdbc.query("""
                SELECT cm.user_id FROM circle_members cm
                WHERE cm.circle_id = ? AND cm.user_id <> ?
                  AND (? = false OR NOT EXISTS (
                      SELECT 1 FROM sos_responses r
                      WHERE r.alert_id = ? AND r.user_id = cm.user_id
                  ))
                ORDER BY cm.user_id
                """, (rs, rowNum) -> rs.getObject("user_id", UUID.class), circleId, authorId,
                repeat, alertId);

        for (UUID recipient : recipients) {
            notifications.dispatch(new NotificationEvent(
                    key, circleId, recipient, NotificationType.SOS_ALERT,
                    title, body, null, alertId
            ));
        }
    }

    private record CircleInfo(String careRecipientName, String address) { }
    private record Alert(UUID id, UUID circleId, UUID createdBy) { }
}
