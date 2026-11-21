package ru.mipt.carebridge.intake;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Maintains persisted scheduled intakes for the next rolling 24 hours. */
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

    // Package-private constructor supports deterministic unit/integration tests.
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
        for (MedicationPlan plan : plans.activeSchedules()) {
            if (plan.asNeeded()) continue;
            for (Instant scheduledAt : timeCalculator.occurrences(plan, now.minus(1, ChronoUnit.DAYS), until)) {
                jdbc.update("""
                        INSERT INTO intakes (id, circle_id, medication_id, scheduled_at)
                        VALUES (?, ?, ?, ?)
                        ON CONFLICT (medication_id, scheduled_at) WHERE as_needed = FALSE DO NOTHING
                        """, UUID.randomUUID(), plan.circleId(), plan.medicationId(),
                        Timestamp.from(scheduledAt));
            }
        }
    }
}
