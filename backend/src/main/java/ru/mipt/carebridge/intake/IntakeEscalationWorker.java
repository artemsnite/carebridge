package ru.mipt.carebridge.intake;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.notification.NotificationDispatcher;
import ru.mipt.carebridge.notification.NotificationEvent;
import ru.mipt.carebridge.notification.NotificationType;
import ru.mipt.carebridge.duty.DutyResolver;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** Claims due intake rows with PostgreSQL row locks; all wave inserts are idempotent. */
@Service
public class IntakeEscalationWorker {
    private static final int BATCH = 100;
    private static final DateTimeFormatter LOCAL_TIME = DateTimeFormatter.ofPattern("HH:mm");
    private final JdbcTemplate jdbc;
    private final NotificationDispatcher notifications;
    private final Clock clock;
    private final DutyResolver duties;

    @Autowired
    public IntakeEscalationWorker(JdbcTemplate jdbc, NotificationDispatcher notifications, DutyResolver duties) {
        this(jdbc, notifications, Clock.systemUTC(), duties);
    }

    IntakeEscalationWorker(JdbcTemplate jdbc, NotificationDispatcher notifications, Clock clock, DutyResolver duties) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.clock = clock;
        this.duties = duties;
    }

    @Transactional
    public int processDue() {
        Instant now = clock.instant();
        List<Due> batch = jdbc.query("""
                SELECT i.id, i.circle_id, i.scheduled_at, i.last_wave,
                       c.escalation_minutes, c.name AS circle_name, c.time_zone,
                       m.name AS medication_name
                FROM intakes i
                JOIN circles c ON c.id = i.circle_id
                JOIN medications m ON m.id = i.medication_id AND m.cancelled_at IS NULL
                WHERE i.as_needed = FALSE AND i.status IN ('SCHEDULED','DUE')
                  AND i.scheduled_at >= m.created_at
                  AND i.scheduled_at <= ?
                  AND (
                    i.last_wave = -1
                    OR (i.last_wave = 0 AND i.scheduled_at
                        + c.escalation_minutes * INTERVAL '1 minute' <= ?)
                    OR (i.last_wave = 1 AND i.scheduled_at
                        + 2 * c.escalation_minutes * INTERVAL '1 minute' <= ?)
                  )
                ORDER BY i.scheduled_at, i.id
                LIMIT ?
                FOR UPDATE OF i SKIP LOCKED
                """, (rs, idx) -> new Due(
                rs.getObject("id", UUID.class), rs.getObject("circle_id", UUID.class),
                rs.getTimestamp("scheduled_at").toInstant(), rs.getInt("last_wave"),
                rs.getInt("escalation_minutes"), rs.getString("circle_name"),
                ZoneId.of(rs.getString("time_zone")), rs.getString("medication_name")), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now), BATCH);

        for (Due intake : batch) {
            int highest = intake.lastWave();
            for (int wave = intake.lastWave() + 1; wave <= 2; wave++) {
                Instant dueAt = intake.scheduledAt().plus((long) wave * intake.escalationMinutes(), ChronoUnit.MINUTES);
                if (dueAt.isAfter(now)) break;
                sendWave(intake, wave, dueAt);
                highest = wave;
            }
            if (highest != intake.lastWave()) {
                jdbc.update("""
                        UPDATE intakes SET status = 'DUE', last_wave = ?
                        WHERE id = ? AND status IN ('SCHEDULED','DUE')
                        """, highest, intake.id());
            }
        }
        return batch.size();
    }

    private void sendWave(Due intake, int wave, Instant dueAt) {
        List<UUID> recipients;
        if (wave == 0) {
            recipients = members(intake.circleId(), "RECIPIENT");
            // Not all circles have a user account for the care recipient yet.
            if (recipients.isEmpty()) recipients = members(intake.circleId(), "OWNER");
        } else if (wave == 1) {
            recipients = duties.active(intake.circleId(), dueAt).stream()
                    .map(DutyResolver.ActiveDuty::userId).distinct().toList();
            if (recipients.isEmpty()) recipients = members(intake.circleId(), "OWNER");
        } else {
            recipients = jdbc.query("""
                    SELECT user_id FROM circle_members WHERE circle_id = ?
                      AND role::text <> 'RECIPIENT'
                    ORDER BY user_id
                    """, (rs, row) -> rs.getObject(1, UUID.class), intake.circleId());
        }
        // Временно используем имя круга, пока нет отдельного короткого имени подопечного.
        String person = intake.circleName();
        boolean isMama = person != null && person.trim().equalsIgnoreCase("Мама");
        String title = wave == 0
                ? (isMama ? "Маме пора принять " : "Пора принять ") + intake.medicationName()
                : (isMama ? "Мама не отметила " : "Не отмечен приём: ") + intake.medicationName();
        if (title.length() > 255) title = title.substring(0, 255);
        String body = "Время приёма: " + intake.scheduledAt()
                .atZone(intake.timeZone()).format(LOCAL_TIME);
        NotificationType type = wave == 0
                ? NotificationType.INTAKE_REMINDER : NotificationType.INTAKE_ESCALATION;
        // A stable event key is critical: retry/restart never inserts the same wave twice.
        String key = "intake:" + intake.id() + ":wave-" + wave;
        for (UUID recipient : recipients) {
            notifications.dispatch(new NotificationEvent(key, intake.circleId(), recipient,
                    type, title, body, intake.id(), null));
        }
    }

    private List<UUID> members(UUID circleId, String role) {
        return jdbc.query("""
                SELECT user_id FROM circle_members
                WHERE circle_id = ? AND role::text = ?
                ORDER BY user_id
                """, (rs, row) -> rs.getObject(1, UUID.class), circleId, role);
    }

    private record Due(UUID id, UUID circleId, Instant scheduledAt,
                       int lastWave, int escalationMinutes,
                       String circleName, ZoneId timeZone, String medicationName) { }
}
