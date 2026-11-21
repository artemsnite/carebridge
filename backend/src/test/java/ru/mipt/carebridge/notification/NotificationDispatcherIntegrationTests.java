package ru.mipt.carebridge.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** REL-03: uniqueness and recovery checked against PostgreSQL, never real Telegram. */
@SpringBootTest
@Testcontainers
@TestPropertySource(properties = "notifications.initial-delay-ms=3600000")
@Import(NotificationDispatcherIntegrationTests.StubConfig.class)
class NotificationDispatcherIntegrationTests {
    private static final long CHAT_ID = 80801234L;

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private NotificationDispatcher dispatcher;

    @Autowired
    private NotificationDeliveryService deliveryService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RecordingTelegramSender sender;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private UUID circleId;
    private UUID recipientId;

    @BeforeEach
    void setUp() {
        // Tests share one isolated Postgres container; no external bot is used.
        jdbc.update("DELETE FROM notifications");
        jdbc.update("DELETE FROM telegram_links");
        jdbc.update("DELETE FROM circles");
        jdbc.update("DELETE FROM users");
        circleId = UUID.randomUUID();
        recipientId = insertUser("owner@example.com");
        jdbc.update("""
                INSERT INTO circles (id, name, care_recipient_name, created_by)
                VALUES (?, 'Семья', 'Мама', ?)
                """, circleId, recipientId);
        jdbc.update("""
                INSERT INTO telegram_links (user_id, telegram_user_id, chat_id)
                VALUES (?, ?, ?)
                """, recipientId, 420000L, CHAT_ID);
        sender.clear();
    }

    @Test
    void duplicateEventCreatesExactlyOneRowPerChannelAndOneTelegramSend() {
        NotificationEvent event = event("intake:123:reminder", recipientId);
        dispatcher.dispatch(event);
        dispatcher.dispatch(event);

        assertEquals(2, count("SELECT count(*) FROM notifications"));
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel = 'APP'"));
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel = 'TELEGRAM'"));
        assertEquals(2, count("SELECT count(*) FROM notifications WHERE delivery_status = 'SENT'"));
        assertEquals(List.of(new SentMessage(CHAT_ID, "Маме пора принять лекарство\n\nВ 13:00")), sender.sent());
    }

    @Test
    void concurrentDuplicateProcessingIsDeduplicatedByPostgres() throws Exception {
        NotificationEvent event = event("intake:456:escalation:wave-1", recipientId);
        int concurrentCalls = 6;
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(concurrentCalls)) {
            @SuppressWarnings("unchecked")
            Future<?>[] futures = new Future[concurrentCalls];
            for (int i = 0; i < concurrentCalls; i++) {
                futures[i] = pool.submit(() -> {
                    start.await();
                    dispatcher.dispatch(event);
                    return null;
                });
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        }
        assertEquals(2, count("SELECT count(*) FROM notifications"));
        assertEquals(List.of(new SentMessage(CHAT_ID, "Маме пора принять лекарство\n\nВ 13:00")), sender.sent());
    }

    @Test
    void immediateDeliveryDoesNotDrainPreviouslyPendingBacklog() {
        sender.failNextCall();
        dispatcher.dispatch(event("intake:previous-failed", recipientId));
        jdbc.update("UPDATE notifications SET next_attempt_at = now() - interval '1 second' WHERE channel='TELEGRAM'");

        dispatcher.dispatch(event("intake:new-event", recipientId));

        assertEquals(4, count("SELECT count(*) FROM notifications"));
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel='TELEGRAM' AND delivery_status='PENDING'"));
        assertEquals(1, sender.sent().size());
    }

    @Test
    void distinctEscalationWavesDeliverIndependently() {
        dispatcher.dispatch(event("intake:123:wave-1", recipientId));
        dispatcher.dispatch(event("intake:123:wave-2", recipientId));
        dispatcher.dispatch(event("intake:123:wave-1", recipientId));

        assertEquals(4, count("SELECT count(*) FROM notifications"));
        assertEquals(2, sender.sent().size());
    }

    @Test
    void neverSendsBeforeTheOuterTransactionCommits() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        NotificationEvent event = event("intake:outer-commit", recipientId);

        tx.executeWithoutResult(status -> {
            dispatcher.dispatch(event);
            assertEquals(2, count("SELECT count(*) FROM notifications"));
            assertTrue(sender.sent().isEmpty(), "The bot must not be invoked before commit");
        });

        assertEquals(2, count("SELECT count(*) FROM notifications"));
        assertEquals(1, sender.sent().size());
    }

    @Test
    void rollbackOfOuterTransactionDoesNotSendOrPersistNotifications() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        NotificationEvent event = event("intake:outer-rollback", recipientId);

        tx.executeWithoutResult(status -> {
            dispatcher.dispatch(event);
            assertEquals(2, count("SELECT count(*) FROM notifications"));
            assertTrue(sender.sent().isEmpty());
            status.setRollbackOnly();
        });

        assertEquals(0, count("SELECT count(*) FROM notifications"));
        assertTrue(sender.sent().isEmpty());
    }

    @Test
    void sameEventDifferentRecipientsHasSeparateNotifications() {
        UUID otherRecipient = insertUser("relative@example.com");
        jdbc.update("""
                INSERT INTO telegram_links (user_id, telegram_user_id, chat_id)
                VALUES (?, ?, ?)
                """, otherRecipient, 420001L, 80805555L);
        dispatcher.dispatch(event("sos:alert-77:wave-1", recipientId));
        dispatcher.dispatch(event("sos:alert-77:wave-1", otherRecipient));

        assertEquals(4, count("SELECT count(*) FROM notifications"));
        assertEquals(List.of(
                new SentMessage(CHAT_ID, "Маме пора принять лекарство\n\nВ 13:00"),
                new SentMessage(80805555L, "Маме пора принять лекарство\n\nВ 13:00")
        ), sender.sent());
    }

    @Test
    void unlinkedUserOnlyGetsInAppNotification() {
        jdbc.update("DELETE FROM telegram_links WHERE user_id = ?", recipientId);
        dispatcher.dispatch(event("intake:789:reminder", recipientId));
        assertEquals(1, count("SELECT count(*) FROM notifications"));
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel = 'APP'"));
        assertTrue(sender.sent().isEmpty());
    }

    @Test
    void unlinkBeforeRetrySkipsTelegramButKeepsAppNotification() {
        sender.failNextCall();
        dispatcher.dispatch(event("intake:unlink-before-retry", recipientId));
        jdbc.update("DELETE FROM telegram_links WHERE user_id = ?", recipientId);
        jdbc.update("UPDATE notifications SET next_attempt_at = now() - interval '1 second' WHERE channel='TELEGRAM'");

        deliveryService.deliverPending();
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel='TELEGRAM' AND delivery_status='SKIPPED'"));
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel='APP' AND delivery_status='SENT'"));
        assertTrue(sender.sent().isEmpty());
    }

    @Test
    void replayAfterLinkingDoesNotSendOldEvent() {
        NotificationEvent event = event("intake:late-link:reminder", recipientId);
        jdbc.update("DELETE FROM telegram_links WHERE user_id = ?", recipientId);
        dispatcher.dispatch(event);
        jdbc.update("""
                INSERT INTO telegram_links (user_id, telegram_user_id, chat_id)
                VALUES (?, ?, ?)
                """, recipientId, 420000L, CHAT_ID);
        dispatcher.dispatch(event);
        assertEquals(1, count("SELECT count(*) FROM notifications"));
        assertTrue(sender.sent().isEmpty());
    }

    @Test
    void failedTelegramCallStaysPendingAndCanBeRetriedWithoutNewRow() {
        sender.failNextCall();
        NotificationEvent event = event("intake:012:reminder", recipientId);
        dispatcher.dispatch(event);
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE delivery_status = 'PENDING'"));

        // Simulate time passing: the next retry uses the existing persisted row.
        jdbc.update("UPDATE notifications SET next_attempt_at = now() - interval '1 second' WHERE channel='TELEGRAM'");
        deliveryService.deliverPending();
        dispatcher.dispatch(event);

        assertEquals(2, count("SELECT count(*) FROM notifications"));
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel='TELEGRAM' AND delivery_status='SENT'"));
        assertEquals(2, sender.attempts());
        assertEquals(List.of(new SentMessage(CHAT_ID, "Маме пора принять лекарство\n\nВ 13:00")), sender.sent());
    }

    @Test
    void previouslyPersistedPendingRecordIsRecoveredByWorker() {
        // A row committed before a restart remains available to a subsequent worker run.
        NotificationEvent event = event("sos:alert-89:wave-1", recipientId);
        jdbc.update("""
                INSERT INTO notifications (
                    id, event_key, circle_id, recipient_id, channel, type,
                    title, body, delivery_status
                ) VALUES (?, ?, ?, ?, 'TELEGRAM', 'SOS_ALERT', ?, ?, 'PENDING')
                """, UUID.randomUUID(), event.eventKey(), circleId, recipientId, event.title(), event.body());

        deliveryService.deliverPending();
        dispatcher.dispatch(event);
        assertEquals(2, count("SELECT count(*) FROM notifications"));
        assertEquals(List.of(new SentMessage(CHAT_ID, "Маме пора принять лекарство\n\nВ 13:00")), sender.sent());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class StubConfig {
        @Bean
        @Primary
        RecordingTelegramSender recordingTelegramSender() {
            return new RecordingTelegramSender();
        }
    }

    private record SentMessage(Long chatId, String text) {}

    /** Test-only recording stub: guarantees that no real Telegram endpoint is contacted. */
    static class RecordingTelegramSender implements TelegramMessageSender {
        private final List<SentMessage> messages = new ArrayList<>();
        private int attempts;
        private boolean failNext;

        @Override
        public synchronized void sendMessage(Long chatId, String text) {
            attempts++;
            if (failNext) {
                failNext = false;
                throw new IllegalStateException("bot unavailable");
            }
            messages.add(new SentMessage(chatId, text));
        }

        synchronized void failNextCall() { failNext = true; }
        synchronized int attempts() { return attempts; }
        synchronized List<SentMessage> sent() { return List.copyOf(messages); }
        synchronized void clear() {
            attempts = 0;
            failNext = false;
            messages.clear();
        }
    }

    private NotificationEvent event(String key, UUID userId) {
        return new NotificationEvent(key, circleId, userId, NotificationType.INTAKE_REMINDER,
                "Маме пора принять лекарство", "В 13:00", UUID.randomUUID(), null);
    }

    private UUID insertUser(String email) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, name, time_zone, accepted_terms_at)
                VALUES (?, ?, 'unused', 'User', 'Europe/Moscow', now())
                """, id, email);
        return id;
    }

    private int count(String query) {
        return jdbc.queryForObject(query, Integer.class);
    }
}
