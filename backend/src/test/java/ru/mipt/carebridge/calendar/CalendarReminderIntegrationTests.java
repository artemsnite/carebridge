package ru.mipt.carebridge.calendar;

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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mipt.carebridge.notification.TelegramMessageSender;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
@Import(CalendarReminderIntegrationTests.TestBotConfig.class)
@TestPropertySource(properties = {
        "notifications.initial-delay-ms=3600000",
        "sos.repeat.initial-delay-ms=3600000",
        "calendar.reminders.initial-delay-ms=3600000",
        "medications.initial-delay-ms=3600000"
})
class CalendarReminderIntegrationTests {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired JdbcTemplate jdbc;
    @Autowired CalendarEventService events;
    @Autowired CalendarReminderWorker worker;
    @Autowired FakeTelegramSender telegram;

    private UUID circleId;
    private UUID owner;
    private UUID relative;
    private static final String EMAIL = "calendar-owner@example.test";

    @BeforeEach
    void setUp() {
        jdbc.execute("DELETE FROM notifications");
        jdbc.execute("DELETE FROM event_participants");
        jdbc.execute("DELETE FROM events");
        jdbc.execute("DELETE FROM telegram_links");
        jdbc.execute("DELETE FROM circle_members");
        jdbc.execute("DELETE FROM circles");
        jdbc.execute("DELETE FROM users");
        telegram.messages.clear();
        telegram.failing = false;

        owner = user("calendar-owner");
        relative = user("calendar-relative");
        circleId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO circles (id, name, care_recipient_name, address, created_by, time_zone)
                VALUES (?, 'Круг', 'Мама', 'ул. Тихая, 1', ?, 'Europe/Moscow')
                """, circleId, owner);
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'OWNER'::member_role)", circleId, owner);
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'RELATIVE'::member_role)", circleId, relative);
        jdbc.update("INSERT INTO telegram_links (user_id, telegram_user_id, chat_id) VALUES (?, 11, 11)", owner);
        jdbc.update("INSERT INTO telegram_links (user_id, telegram_user_id, chat_id) VALUES (?, 12, 12)", relative);
    }

    @Test
    void bothRemindersReachParticipantsOnceEvenAfterRestart() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant starts = now.plus(24, ChronoUnit.HOURS);
        var event = events.create(circleId, EMAIL, request(starts, null));

        assertEquals(2, worker.processDue(now));
        assertEquals(2, telegram.messages.size());
        assertEquals(2, count("SELECT count(*) FROM notifications WHERE type = 'EVENT_REMINDER' AND channel = 'APP'"));
        assertEquals(2, worker.processDue(now));
        assertEquals(2, telegram.messages.size());

        Instant twoHoursBefore = starts.minus(2, ChronoUnit.HOURS);
        assertEquals(2, worker.processDue(twoHoursBefore));
        assertEquals(4, telegram.messages.size());
        assertEquals(4, count("SELECT count(*) FROM notifications WHERE type = 'EVENT_REMINDER' AND channel = 'APP'"));
        assertEquals(2, worker.processDue(twoHoursBefore));
        assertEquals(4, telegram.messages.size());
        assertTrue(telegram.messages.stream().anyMatch(text -> text.contains("Событие завтра")));
        assertTrue(telegram.messages.stream().anyMatch(text -> text.contains("через 2 часа")));
        assertEquals(4, count("SELECT count(*) FROM notifications WHERE event_key LIKE ? AND channel = 'TELEGRAM'",
                "calendar:" + event.id() + ":%"));
    }

    @Test
    void weeklyAndEveryTwoDaysOccurrencesAreExpanded() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant starts = now.plus(24, ChronoUnit.HOURS);
        DayOfWeek weekday = starts.atZone(java.time.ZoneId.of("Europe/Moscow")).getDayOfWeek();
        var weekly = new CalendarEventRequest.Recurrence(
                CalendarEventRequest.Recurrence.Type.WEEKLY, List.of(weekday), null, null
        );
        var interval = new CalendarEventRequest.Recurrence(
                CalendarEventRequest.Recurrence.Type.INTERVAL, null, 2, null
        );
        events.create(circleId, EMAIL, request(starts.minus(7, ChronoUnit.DAYS), weekly));
        events.create(circleId, EMAIL, request(starts.minus(2, ChronoUnit.DAYS), interval));

        assertEquals(4, worker.processDue(now));
        assertEquals(4, telegram.messages.size());
    }

    @Test
    void updateCancelsPendingTelegramAndOldFutureReminders() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant starts = now.plus(24, ChronoUnit.HOURS);
        var event = events.create(circleId, EMAIL, request(starts, null));
        telegram.failing = true;
        worker.processDue(now);
        assertEquals(2, count("SELECT count(*) FROM notifications WHERE delivery_status = 'PENDING'"));

        events.update(circleId, event.id(), EMAIL, request(starts.plus(3, ChronoUnit.DAYS), null));
        assertEquals(2, count("SELECT count(*) FROM notifications WHERE delivery_status = 'SKIPPED'"));
        assertEquals(0, worker.processDue(starts.minus(2, ChronoUnit.HOURS)));
        assertEquals(2, count("SELECT count(*) FROM notifications WHERE type = 'EVENT_REMINDER' AND channel = 'APP'"));
    }

    @Test
    void deletePreventsFutureReminders() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        var event = events.create(circleId, EMAIL, request(now.plus(24, ChronoUnit.HOURS), null));
        telegram.failing = true;
        worker.processDue(now);
        events.delete(circleId, event.id(), EMAIL);
        assertEquals(2, count("SELECT count(*) FROM notifications WHERE delivery_status = 'SKIPPED'"));
        assertEquals(0, worker.processDue(now.plus(22, ChronoUnit.HOURS)));
        assertEquals(2, count("SELECT count(*) FROM notifications WHERE type = 'EVENT_REMINDER' AND channel = 'APP'"));
    }

    private CalendarEventRequest request(Instant start, CalendarEventRequest.Recurrence rule) {
        return new CalendarEventRequest(
                "Приём у врача", CalendarEventRequest.Kind.DOCTOR_APPOINTMENT,
                "Поликлиника", start, start.plus(1, ChronoUnit.HOURS), rule,
                List.of(owner, relative), "Поликлиника № 12"
        );
    }

    private UUID user(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, name, accepted_terms_at)
                VALUES (?, ?, 'unused', ?, now())
                """, id, name + "@example.test", name);
        return id;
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
        final List<String> messages = new ArrayList<>();
        boolean failing;

        @Override
        public void sendMessage(Long chatId, String text) {
            if (failing) {
                throw new IllegalStateException("Telegram unavailable");
            }
            messages.add(chatId + ":" + text);
        }
    }
}
