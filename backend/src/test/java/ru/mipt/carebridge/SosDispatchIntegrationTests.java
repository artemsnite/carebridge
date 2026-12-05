package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mipt.carebridge.entity.SosResponseKind;
import ru.mipt.carebridge.exception.SosStateConflictException;
import ru.mipt.carebridge.notification.TelegramMessageSender;
import ru.mipt.carebridge.notification.NotificationDispatcher;
import ru.mipt.carebridge.service.DiaryService;
import ru.mipt.carebridge.entity.DiaryEntryKind;
import ru.mipt.carebridge.service.SosAlertService;
import ru.mipt.carebridge.service.SosDispatchService;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@Import(SosDispatchIntegrationTests.TestBotConfig.class)
@TestPropertySource(properties = {
        "notifications.initial-delay-ms=3600000",
        "sos.repeat.initial-delay-ms=3600000",
        "sos.repeat.delay-ms=180000"
})
class SosDispatchIntegrationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired JdbcTemplate jdbc;
    @Autowired SosAlertService sos;
    @Autowired DiaryService diary;
    @Autowired SosDispatchService dispatch;
    @Autowired NotificationDispatcher notifications;
    @Autowired PlatformTransactionManager transactions;
    @Autowired FakeTelegramSender telegram;

    private UUID circleId;
    private String authorEmail;
    private String caregiverEmail;

    @BeforeEach
    void setUp() {
        jdbc.execute("DELETE FROM notifications");
        jdbc.execute("DELETE FROM sos_responses");
        jdbc.execute("DELETE FROM sos_alerts");
        jdbc.execute("DELETE FROM telegram_links");
        jdbc.execute("DELETE FROM circle_members");
        jdbc.execute("DELETE FROM circles");
        jdbc.execute("DELETE FROM users");
        telegram.clear();

        UUID author = createUser("author");
        UUID owner = createUser("owner");
        UUID caregiver = createUser("caregiver");
        UUID relative = createUser("relative");
        UUID unlinked = createUser("unlinked");
        authorEmail = "author@example.test";
        caregiverEmail = "caregiver@example.test";
        circleId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO circles (id, name, care_recipient_name, address, created_by)
                VALUES (?, 'Семья', 'Мама', 'ул. Лесная, 5', ?)
                """, circleId, author);
        member(author, "RELATIVE");
        member(owner, "OWNER");
        member(caregiver, "CAREGIVER");
        member(relative, "RELATIVE");
        member(unlinked, "RECIPIENT");
        link(author, 101);
        link(owner, 102);
        link(caregiver, 103);
        link(relative, 104);
    }

    @Test
    void sendsToAllLinkedMembersExceptAuthor() {
        UUID key = UUID.randomUUID();
        var alert = sos.create(circleId, key, null, authorEmail);

        assertEquals(3, telegram.messages().size());
        assertEquals(List.of(102L, 103L, 104L), telegram.chatIds());
        assertEquals(4, count("SELECT count(*) FROM notifications WHERE channel = 'APP'"));
        assertEquals(3, count("SELECT count(*) FROM notifications WHERE channel = 'TELEGRAM'"));
        assertEquals(0, count("SELECT count(*) FROM notifications WHERE recipient_id = ?", idOf("author")));
        assertTrue(telegram.messages().stream().allMatch(message -> message.text().contains("ул. Лесная, 5")));
        assertEquals(0, count("SELECT count(*) FROM notifications WHERE alert_id = ? AND type <> 'SOS_ALERT'", alert.getId()));

        sos.create(circleId, key, null, authorEmail);
        assertEquals(3, telegram.messages().size());
    }

    @Test
    void repeatsOnceAfterThreeMinutesWithoutGoing() {
        var alert = sos.create(circleId, UUID.randomUUID(), null, authorEmail);
        Instant created = createdAt(alert.getId());

        assertEquals(0, process(created.plusSeconds(179)));
        assertEquals(1, process(created.plusSeconds(181)));
        assertEquals(0, process(created.plusSeconds(360)));

        assertEquals(6, telegram.messages().size());
        assertEquals(3, count("SELECT count(*) FROM notifications WHERE channel = 'TELEGRAM' AND event_key = ?",
                "sos:" + alert.getId() + ":repeat"));
        assertEquals(4, count("SELECT count(*) FROM notifications WHERE channel = 'APP' AND event_key = ?",
                "sos:" + alert.getId() + ":repeat"));
        assertTrue(telegram.messages().stream().skip(3)
                .allMatch(message -> message.text().contains("Напоминание: сигнал SOS")));
    }

    @Test
    void demoIntervalIsConfigurableToThirtySeconds() {
        var alert = sos.create(circleId, UUID.randomUUID(), null, authorEmail);
        var demoDispatch = new SosDispatchService(jdbc, notifications, 30000);
        Instant created = createdAt(alert.getId());

        assertEquals(0, new TransactionTemplate(transactions).execute(
                status -> demoDispatch.processDue(created.plusSeconds(29))).intValue());

        assertEquals(1, new TransactionTemplate(transactions).execute(
                status -> demoDispatch.processDue(created.plusSeconds(31))).intValue());
        assertEquals(6, telegram.messages().size());
    }

    @Test
    void doesNotRepeatAfterGoingResponse() {
        var alert = sos.create(circleId, UUID.randomUUID(), null, authorEmail);
        sos.respond(circleId, alert.getId(), SosResponseKind.GOING, caregiverEmail);

        assertEquals(0, process(createdAt(alert.getId()).plusSeconds(181)));
        assertEquals(3, telegram.messages().size());
        assertEquals(0, count("SELECT count(*) FROM notifications WHERE event_key = ?",
                "sos:" + alert.getId() + ":repeat"));
    }

    @Test
    void repeatExcludesMembersWhoAlreadyResponded() {
        var alert = sos.create(circleId, UUID.randomUUID(), null, authorEmail);
        sos.respond(circleId, alert.getId(), SosResponseKind.CALLING, caregiverEmail);
        sos.respond(circleId, alert.getId(), SosResponseKind.UNAVAILABLE, "relative@example.test");

        assertEquals(1, process(createdAt(alert.getId()).plusSeconds(181)));
        assertEquals(4, telegram.messages().size());
        assertEquals(List.of(102L), telegram.messages().stream().skip(3).map(Sent::chatId).toList());
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel = 'TELEGRAM' AND event_key = ?",
                "sos:" + alert.getId() + ":repeat"));
        assertEquals(2, count("SELECT count(*) FROM notifications WHERE channel = 'APP' AND event_key = ?",
                "sos:" + alert.getId() + ":repeat"));
    }

    @Test
    void resolvedAlertWrittenToDiaryOnceAndDoesNotRepeat() {
        var alert = sos.create(circleId, UUID.randomUUID(), null, authorEmail);
        sos.resolve(circleId, alert.getId(), "Помощь больше не нужна", caregiverEmail);
        assertThrows(SosStateConflictException.class,
                () -> sos.resolve(circleId, alert.getId(), null, caregiverEmail));

        var entries = diary.list(circleId, authorEmail, null, 30).items();
        assertEquals(1, entries.size());
        var entry = entries.getFirst();
        assertEquals(DiaryEntryKind.SOS_RESOLVED, entry.kind());
        assertEquals(alert.getId(), entry.alertId());
        assertEquals(idOf("caregiver"), entry.author().getId());
        assertEquals("Тревога закрыта: Помощь больше не нужна", entry.text());

        assertEquals(0, process(createdAt(alert.getId()).plusSeconds(181)));
        assertEquals(3, telegram.messages().size());
    }

    private int process(Instant at) {
        return new TransactionTemplate(transactions).execute(status -> dispatch.processDue(at));
    }

    private Instant createdAt(UUID alertId) {
        return jdbc.queryForObject("SELECT created_at FROM sos_alerts WHERE id = ?",
                java.sql.Timestamp.class, alertId).toInstant();
    }

    private UUID createUser(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, name, accepted_terms_at)
                VALUES (?, ?, 'unused', ?, now())
                """, id, name + "@example.test", name);
        return id;
    }

    private UUID idOf(String name) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, name + "@example.test");
    }

    private void member(UUID userId, String role) {
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, ?::member_role)",
                circleId, userId, role);
    }

    private void link(UUID userId, long chatId) {
        jdbc.update("""
                INSERT INTO telegram_links (user_id, telegram_user_id, chat_id)
                VALUES (?, ?, ?)
                """, userId, chatId, chatId);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestBotConfig {
        @Bean
        @Primary
        FakeTelegramSender fakeTelegramSender() {
            return new FakeTelegramSender();
        }
    }

    static class FakeTelegramSender implements TelegramMessageSender {
        private final List<Sent> messages = new ArrayList<>();

        @Override
        public synchronized void sendMessage(Long chatId, String text) {
            messages.add(new Sent(chatId, text));
        }

        synchronized List<Sent> messages() {
            return List.copyOf(messages);
        }

        synchronized List<Long> chatIds() {
            return messages.stream().map(Sent::chatId).sorted().toList();
        }

        synchronized void clear() {
            messages.clear();
        }
    }

    record Sent(Long chatId, String text) { }
}
