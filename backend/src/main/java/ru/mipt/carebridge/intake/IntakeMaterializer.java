package ru.mipt.carebridge.intake;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Reconciles, rather than merely appends, pending intakes in the rolling 24-hour window. */
@Service
public class IntakeMaterializer {
    private final MedicationPlanSource plans;
    private final IntakeTimeCalculator timeCalculator;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    @Autowired
    public IntakeMaterializer(MedicationPlanSource plans, IntakeTimeCalculator timeCalculator,
                              JdbcTemplate jdbc) {
        this(plans, timeCalculator, jdbc, Clock.systemUTC());
    }

    IntakeMaterializer(MedicationPlanSource plans, IntakeTimeCalculator timeCalculator,
                       JdbcTemplate jdbc, Clock clock) {
        this.plans = plans;
        this.timeCalculator = timeCalculator;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public void fillNext24Hours() {
        Instant now = clock.instant();
        Instant until = now.plus(1, ChronoUnit.DAYS);
        Instant grace = now.minusSeconds(60);
        Map<UUID, Set<Instant>> expected = new HashMap<>();
        Map<UUID, UUID> circles = new HashMap<>();
        List<MedicationPlan> active = plans.activeSchedules();
        for (MedicationPlan plan : active) {
            if (plan.asNeeded()) continue;
            circles.put(plan.medicationId(), plan.circleId());
            Set<Instant> times = expected.computeIfAbsent(plan.medicationId(), unused -> new HashSet<>());
            for (Instant at : timeCalculator.occurrences(plan, grace, until)) {
                // No historical reminders for a medicine that was created later.
                if (plan.createdAt() != null && at.isBefore(plan.createdAt())) continue;
                times.add(at);
            }
        }

        // Lock pending rows so the escalation worker cannot claim a row while it is
        // being removed for a changed/cancelled schedule. Historical marks survive.
        List<FutureIntake> future = jdbc.query("""
                SELECT id, medication_id, scheduled_at FROM intakes
                WHERE as_needed = FALSE AND status IN ('SCHEDULED','DUE')
                  AND marked_at IS NULL AND scheduled_at >= ? AND scheduled_at < ?
                FOR UPDATE
                """, (rs, index) -> new FutureIntake(
                rs.getObject("id", UUID.class),
                rs.getObject("medication_id", UUID.class),
                rs.getTimestamp("scheduled_at").toInstant()),
                Timestamp.from(now), Timestamp.from(until));
        for (FutureIntake old : future) {
            if (expected.getOrDefault(old.medicationId(), Set.of()).contains(old.scheduledAt())) continue;
            // Unsent Telegram notices of superseded intakes must not be retried.
            jdbc.update("""
                    UPDATE notifications SET delivery_status = 'SKIPPED'
                    WHERE intake_id = ? AND channel = 'TELEGRAM'
                      AND delivery_status = 'PENDING'
                      AND type IN ('INTAKE_REMINDER','INTAKE_ESCALATION')
                    """, old.id());
            jdbc.update("DELETE FROM intakes WHERE id = ?", old.id());
        }

        // Even a cancelled dose already due is not allowed to keep sending
        // previously queued Telegram waves. Sent APP entries remain audit history.
        jdbc.update("""
                UPDATE notifications n SET delivery_status = 'SKIPPED'
                FROM intakes i JOIN medications m ON m.id = i.medication_id
                WHERE n.intake_id = i.id AND m.cancelled_at IS NOT NULL
                  AND n.channel = 'TELEGRAM' AND n.delivery_status = 'PENDING'
                  AND n.type IN ('INTAKE_REMINDER','INTAKE_ESCALATION')
                """);

        for (Map.Entry<UUID, Set<Instant>> med : expected.entrySet()) {
            for (Instant at : med.getValue()) {
                jdbc.update("""
                        INSERT INTO intakes (id, circle_id, medication_id, scheduled_at)
                        VALUES (?, ?, ?, ?)
                        ON CONFLICT (medication_id, scheduled_at) WHERE as_needed = FALSE DO NOTHING
                        """, UUID.randomUUID(), circles.get(med.getKey()), med.getKey(),
                        Timestamp.from(at));
            }
        }
    }

    private record FutureIntake(UUID id, UUID medicationId, Instant scheduledAt) { }
}
