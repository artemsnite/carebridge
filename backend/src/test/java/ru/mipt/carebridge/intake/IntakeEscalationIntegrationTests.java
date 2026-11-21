package ru.mipt.carebridge.intake;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mipt.carebridge.notification.NotificationDeliveryService;
import ru.mipt.carebridge.notification.NotificationDispatcher;
import ru.mipt.carebridge.notification.TelegramMessageSender;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;
import java.util.Optional;
import static org.mockito.Mockito.*;

import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Real PostgreSQL constraints and V12/V13 migration scripts, but no real Telegram.
 * The MED-01–03 schema here is a small test fixture, NOT a substitute for the
 * upstream V11 migration (which must be tested separately after merging).
 */
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IntakeEscalationIntegrationTests {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    private JdbcTemplate jdbc;
    private PlatformTransactionManager transactions;
    private TransactionTemplate tx;
    private final List<String> telegramMessages = new ArrayList<>();

    @BeforeAll
    void schema() throws Exception {
        var dataSource = new DriverManagerDataSource(postgres.getJdbcUrl(),
                postgres.getUsername(), postgres.getPassword());
        jdbc = new JdbcTemplate(dataSource);
        transactions = new org.springframework.jdbc.datasource.DataSourceTransactionManager(dataSource);
        tx = new TransactionTemplate(transactions);
        // Minimal fixture of base tables. Apply actual SQL for V12 + V13.
        jdbc.execute("""
                CREATE TABLE users (id UUID PRIMARY KEY, name TEXT NOT NULL)
                """);
        jdbc.execute("""
                CREATE TABLE circles (id UUID PRIMARY KEY, time_zone TEXT NOT NULL, care_recipient_name TEXT NOT NULL)
                """);
        jdbc.execute("""
                CREATE TYPE member_role AS ENUM ('OWNER','RELATIVE','CAREGIVER','RECIPIENT')
                """);
        jdbc.execute("""
                CREATE TABLE circle_members (circle_id UUID NOT NULL REFERENCES circles(id),
                  user_id UUID NOT NULL REFERENCES users(id), role member_role NOT NULL,
                  PRIMARY KEY (circle_id, user_id))
                """);
        jdbc.execute("""
                CREATE TABLE medications (id UUID PRIMARY KEY, circle_id UUID NOT NULL REFERENCES circles(id),
                  name TEXT NOT NULL, dosage TEXT NOT NULL)
                """);
        jdbc.execute("""
                CREATE TABLE medication_schedules (id UUID PRIMARY KEY, medication_id UUID NOT NULL REFERENCES medications(id),
                  as_needed BOOLEAN NOT NULL DEFAULT FALSE, times TEXT[], start_date DATE)
                """);
        jdbc.execute("CREATE TABLE telegram_links (user_id UUID PRIMARY KEY REFERENCES users(id), chat_id BIGINT NOT NULL)");
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V12__notifications.sql"));
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V12__intakes.sql"));
        }
    }

    @BeforeEach
    void clean() {
        telegramMessages.clear();
        jdbc.execute("TRUNCATE notifications, intakes, telegram_links, medication_schedules, " +
                "medications, circle_members, circles, users CASCADE");
    }

    private Scenario setup(Instant at) {
        UUID circle = UUID.randomUUID(), medication = UUID.randomUUID();
        UUID recipient = UUID.randomUUID(), owner = UUID.randomUUID(), caregiver = UUID.randomUUID();
        for (UUID user : List.of(recipient, owner, caregiver)) {
            jdbc.update("INSERT INTO users (id, name) VALUES (?, ?)", user, "Test user");
        }
        jdbc.update("INSERT INTO circles (id, time_zone, care_recipient_name, escalation_minutes) VALUES (?, 'UTC', 'Мама', 30)", circle);
        jdbc.update("INSERT INTO medications (id, circle_id, name, dosage) VALUES (?, ?, 'Sample medicine', 'As prescribed')",
                medication, circle);
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'OWNER')", circle, owner);
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'RECIPIENT')", circle, recipient);
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'CAREGIVER')", circle, caregiver);
        UUID intakeId = UUID.randomUUID();
        jdbc.update("INSERT INTO intakes (id, circle_id, medication_id, scheduled_at) VALUES (?, ?, ?, ?)",
                intakeId, circle, medication, Timestamp.from(at));
        return new Scenario(intakeId, circle, medication, recipient, owner, caregiver);
    }

    private IntakeEscalationWorker workerAt(Instant now) {
        TelegramMessageSender fakeSender = (chat, text) -> telegramMessages.add(chat + ":" + text);
        var delivery = new NotificationDeliveryService(jdbc, fakeSender);
        var dispatcher = new NotificationDispatcher(jdbc, delivery);
        return new IntakeEscalationWorker(jdbc, dispatcher, Clock.fixed(now, ZoneOffset.UTC));
    }

    private int tick(IntakeEscalationWorker worker) {
        return tx.execute(status -> worker.processDue());
    }

    @Test
    void reminderFiresWithinSixtySecondsOfDueTime() {
        Instant scheduled = Instant.parse("2026-11-21T13:00:00Z");
        var scenario = setup(scheduled);
        tick(workerAt(scheduled.plusSeconds(30)));
        assertEquals(1, count("INTAKE_REMINDER"));
        assertEquals(0, count("INTAKE_ESCALATION"));
        assertEquals(0, jdbc.queryForObject("SELECT last_wave FROM intakes WHERE id = ?", Integer.class,
                scenario.intakeId()));
    }

    @Test
    void restartAndReprocessingCannotCreateDuplicateNotifications() {
        Instant scheduled = Instant.parse("2026-11-21T13:00:00Z");
        setup(scheduled);
        tick(workerAt(scheduled.plusSeconds(30)));
        assertEquals(1, count("INTAKE_REMINDER"));
        // Simulate a new backend worker after restart against the same durable DB.
        tick(workerAt(scheduled.plusSeconds(40)));
        assertEquals(1, count("INTAKE_REMINDER"));
        tick(workerAt(scheduled.plusSeconds(31 * 60)));
        assertEquals(1, count("INTAKE_ESCALATION"));
        tick(workerAt(scheduled.plusSeconds(31 * 60)));
        assertEquals(1, count("INTAKE_ESCALATION"));
        tick(workerAt(scheduled.plusSeconds(61 * 60)));
        assertEquals(4, count("INTAKE_ESCALATION")); // owner wave 1 + three circle members wave 2
    }

    @Test
    void markingStopsFurtherEscalation() {
        Instant scheduled = Instant.now().minusSeconds(20);
        var s = setup(scheduled);
        tick(workerAt(scheduled.plusSeconds(30)));

        // A caregiver is allowed to mark on behalf of the recipient.
        var repo = mock(UserRepository.class);
        var user = new User();
        user.setId(s.caregiver());
        user.setEmail("caregiver@example.test");
        when(repo.findByEmail("caregiver@example.test")).thenReturn(Optional.of(user));
        var permissions = mock(PermissionMatrix.class);
        when(permissions.require(s.circleId(), s.caregiver(),
                PermissionMatrix.Section.CIRCLE, PermissionMatrix.Action.READ))
                .thenReturn(CircleRole.CAREGIVER);
        var service = new IntakeService(jdbc, repo, permissions);
        var marked = tx.execute(status -> service.mark(s.circleId(), s.intakeId(),
                new MarkIntakeRequest(IntakeStatus.TAKEN, "Сиделка подтвердила"),
                "caregiver@example.test"));
        assertNotNull(marked);
        assertEquals(s.caregiver(), marked.markedBy().id());
        tick(workerAt(scheduled.plusSeconds(61 * 60)));
        assertEquals(0, count("INTAKE_ESCALATION"));
    }

    @Test
    void asNeededIsExcludedFromReminderProcessing() {
        Instant scheduled = Instant.parse("2026-11-21T13:00:00Z");
        var s = setup(scheduled);
        jdbc.update("DELETE FROM intakes WHERE id = ?", s.intakeId());
        jdbc.update("""
                INSERT INTO intakes (id, circle_id, medication_id, scheduled_at,
                                     as_needed, status, marked_by, marked_at)
                VALUES (?, ?, ?, ?, true, 'TAKEN', ?, now())
                """, UUID.randomUUID(), s.circleId(), s.medicationId(),
                Timestamp.from(scheduled), s.caregiver());
        tick(workerAt(scheduled.plusSeconds(61 * 60)));
        assertEquals(0, count("INTAKE_REMINDER"));
    }

    private int count(String type) {
        return jdbc.queryForObject("SELECT count(*) FROM notifications WHERE type = ?", Integer.class, type);
    }

    private record Scenario(UUID intakeId, UUID circleId, UUID medicationId,
                            UUID recipient, UUID owner, UUID caregiver) { }
}
