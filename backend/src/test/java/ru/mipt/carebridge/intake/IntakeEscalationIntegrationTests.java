package ru.mipt.carebridge.intake;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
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
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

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

        jdbc.execute("""
                CREATE TABLE users (id UUID PRIMARY KEY, name TEXT NOT NULL)
                """);
        jdbc.execute("""
                CREATE TABLE circles (id UUID PRIMARY KEY, name TEXT NOT NULL, time_zone TEXT NOT NULL, care_recipient_name TEXT NOT NULL)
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
                  name TEXT NOT NULL, dosage TEXT NOT NULL,
                  created_at TIMESTAMPTZ NOT NULL DEFAULT now(), cancelled_at TIMESTAMPTZ)
                """);
        jdbc.execute("""
                CREATE TABLE medication_schedules (id UUID PRIMARY KEY, medication_id UUID NOT NULL REFERENCES medications(id),
                  as_needed BOOLEAN NOT NULL DEFAULT FALSE, times TEXT[], start_date DATE)
                """);
        jdbc.execute("CREATE TABLE telegram_links (user_id UUID PRIMARY KEY REFERENCES users(id), chat_id BIGINT NOT NULL)");
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V13__notifications.sql"));
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V14__intakes.sql"));
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V19__duties.sql"));
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V27__notification_targets.sql"));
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
        jdbc.update("INSERT INTO circles (id, name, time_zone, care_recipient_name, escalation_minutes) VALUES (?, 'Мама', 'UTC', 'Галина Ивановна', 30)", circle);
        jdbc.update("INSERT INTO medications (id, circle_id, name, dosage, created_at) VALUES (?, ?, 'Метформин', 'По назначению', ?)",
                medication, circle, Timestamp.from(at.minusSeconds(86400)));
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
        var resolver = mock(ru.mipt.carebridge.duty.DutyResolver.class);
        when(resolver.active(any(UUID.class), any(Instant.class))).thenAnswer(inv -> {
            UUID circleId = inv.getArgument(0);
            Instant at = inv.getArgument(1);
            var local = at.atZone(ZoneOffset.UTC);
            return jdbc.query("""
                    SELECT d.id, d.user_id, u.name, d.end_time
                    FROM duties d JOIN users u ON u.id = d.user_id
                    WHERE d.circle_id = ? AND d.valid_from <= ?
                      AND (d.valid_until IS NULL OR d.valid_until >= ?)
                      AND d.start_time <= ? AND d.end_time > ?
                      AND position(',' || ? || ',' in ',' || trim(both ',' from d.days_of_week) || ',') > 0
                    """, (rs, row) -> new ru.mipt.carebridge.duty.DutyResolver.ActiveDuty(
                    rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3),
                    rs.getTime(4).toLocalTime().atDate(local.toLocalDate()).toInstant(ZoneOffset.UTC)),
                    circleId, java.sql.Date.valueOf(local.toLocalDate()),
                    java.sql.Date.valueOf(local.toLocalDate()),
                    java.sql.Time.valueOf(local.toLocalTime()), java.sql.Time.valueOf(local.toLocalTime()),
                    Integer.toString(local.getDayOfWeek().getValue()));
        });
        return new IntakeEscalationWorker(jdbc, dispatcher, Clock.fixed(now, ZoneOffset.UTC), resolver);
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

        tick(workerAt(scheduled.plusSeconds(40)));
        assertEquals(1, count("INTAKE_REMINDER"));
        tick(workerAt(scheduled.plusSeconds(31 * 60)));
        assertEquals(1, count("INTAKE_ESCALATION"));
        tick(workerAt(scheduled.plusSeconds(31 * 60)));
        assertEquals(1, count("INTAKE_ESCALATION"));
        tick(workerAt(scheduled.plusSeconds(61 * 60)));
        assertEquals(3, count("INTAKE_ESCALATION"));
    }

    @Test
    void apiEscalationMatchesRecipientsForMultipleIntakes() {
        Instant scheduled = Instant.parse("2026-11-22T13:00:00Z");
        var scenario = setup(scheduled);
        jdbc.update("""
                INSERT INTO intakes (id, circle_id, medication_id, scheduled_at)
                VALUES (?, ?, ?, ?)
                """, UUID.randomUUID(), scenario.circleId(), scenario.medicationId(),
                Timestamp.from(scheduled.plusSeconds(3600)));

        var repository = mock(UserRepository.class);
        var owner = new User();
        owner.setId(scenario.owner());
        owner.setEmail("owner@example.test");
        when(repository.findByEmail("owner@example.test")).thenReturn(Optional.of(owner));
        var permissions = mock(PermissionMatrix.class);
        when(permissions.require(scenario.circleId(), scenario.owner(),
                PermissionMatrix.Section.CIRCLE, PermissionMatrix.Action.READ))
                .thenReturn(CircleRole.OWNER);

        var monitoredJdbc = spy(jdbc);
        var service = new IntakeService(monitoredJdbc, repository, permissions);
        List<IntakeResponse> intakes = service.list(scenario.circleId(),
                LocalDate.of(2026, 11, 22), "owner@example.test");
        assertEquals(2, intakes.size());
        for (var intake : intakes) {
            assertEquals(Set.of(scenario.recipient()), ids(intake.escalation().get(0)));
            assertEquals(Set.of(scenario.owner()), ids(intake.escalation().get(1)));
            assertEquals(Set.of(scenario.owner(), scenario.caregiver()),
                    ids(intake.escalation().get(2)));
        }
        long settingsReads = mockingDetails(monitoredJdbc).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("queryForObject"))
                .filter(call -> call.getArguments().length > 0
                        && String.valueOf(call.getArguments()[0]).contains("FROM circles WHERE id"))
                .count();
        long membersReads = mockingDetails(monitoredJdbc).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("query"))
                .filter(call -> call.getArguments().length > 1
                        && call.getArguments()[1] instanceof RowMapper)
                .filter(call -> String.valueOf(call.getArguments()[0]).contains("FROM circle_members cm"))
                .count();
        assertEquals(1L, settingsReads);
        assertEquals(1L, membersReads);
    }

    private Set<UUID> ids(IntakeResponse.EscalationStep step) {
        return step.recipients().stream().map(IntakeResponse.UserRef::id)
                .collect(Collectors.toSet());
    }

    @Test
    void markingStopsFurtherEscalation() {
        Instant scheduled = Instant.now().minusSeconds(20);
        var s = setup(scheduled);
        tick(workerAt(scheduled.plusSeconds(30)));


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

    @Test
    void firstEscalationGoesToOnDutyCaregiver() {
        Instant scheduled = Instant.parse("2026-11-23T09:00:00Z");
        var scenario = setup(scheduled);
        jdbc.update("""
                INSERT INTO duties (id, circle_id, user_id, created_by, start_time, end_time,
                                    days_of_week, valid_from)
                VALUES (?, ?, ?, ?, '09:00', '18:00', ',1,2,3,4,5,', '2026-11-01')
                """, UUID.randomUUID(), scenario.circleId(), scenario.caregiver(), scenario.owner());
        tick(workerAt(scheduled.plusSeconds(31 * 60)));
        Set<UUID> firstWave = Set.copyOf(jdbc.query("""
                SELECT recipient_id FROM notifications WHERE event_key = ?
                """, (rs, row) -> rs.getObject(1, UUID.class),
                "intake:" + scenario.intakeId() + ":wave-1"));
        assertEquals(Set.of(scenario.caregiver()), firstWave);
    }

    @Test
    void withoutDutyFirstEscalationGoesToOwner() {
        Instant scheduled = Instant.parse("2026-11-23T09:00:00Z");
        var scenario = setup(scheduled);
        tick(workerAt(scheduled.plusSeconds(31 * 60)));
        Set<UUID> firstWave = Set.copyOf(jdbc.query("""
                SELECT recipient_id FROM notifications WHERE event_key = ?
                """, (rs, row) -> rs.getObject(1, UUID.class),
                "intake:" + scenario.intakeId() + ":wave-1"));
        assertEquals(Set.of(scenario.owner()), firstWave);
    }

    private int count(String type) {
        return jdbc.queryForObject("SELECT count(*) FROM notifications WHERE type = ?", Integer.class, type);
    }

    private record Scenario(UUID intakeId, UUID circleId, UUID medicationId,
                            UUID recipient, UUID owner, UUID caregiver) { }
}
