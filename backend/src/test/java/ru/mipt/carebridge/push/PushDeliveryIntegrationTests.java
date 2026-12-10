package ru.mipt.carebridge.push;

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
import ru.mipt.carebridge.notification.NotificationDispatcher;
import ru.mipt.carebridge.notification.NotificationEvent;
import ru.mipt.carebridge.notification.NotificationType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
@Import(PushDeliveryIntegrationTests.StubConfig.class)
@TestPropertySource(properties = {
        "notifications.initial-delay-ms=3600000",
        "push.initial-delay-ms=3600000",
        "push.vapid.public-key=test-public-key",
        "push.vapid.private-key=test-private-key"
})
class PushDeliveryIntegrationTests {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired JdbcTemplate jdbc;
    @Autowired PushSubscriptionService subscriptions;
    @Autowired PushDeliveryService delivery;
    @Autowired NotificationDispatcher dispatcher;
    @Autowired FakeSender sender;

    UUID circleId;
    UUID owner;

    @BeforeEach
    void setup() {
        jdbc.update("DELETE FROM notifications");
        jdbc.update("DELETE FROM push_subscriptions");
        jdbc.update("DELETE FROM telegram_links");
        jdbc.update("DELETE FROM circles");
        jdbc.update("DELETE FROM users");
        owner = UUID.randomUUID();
        circleId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, name, time_zone, accepted_terms_at)
                VALUES (?, 'push@example.org', 'unused', 'User', 'Europe/Moscow', now())
                """, owner);
        jdbc.update("INSERT INTO circles (id, name, care_recipient_name, created_by) VALUES (?, 'Home', 'Recipient', ?)",
                circleId, owner);
        sender.clear();
    }

    @Test
    void sosAndEscalationCreatePushWithNoDuplicates() {
        subscribe("https://fcm.googleapis.com/fcm/send/first");
        dispatcher.dispatch(event("sos:one:initial", NotificationType.SOS_ALERT));
        dispatcher.dispatch(event("sos:one:initial", NotificationType.SOS_ALERT));
        dispatcher.dispatch(event("intake:one:wave-1", NotificationType.INTAKE_ESCALATION));

        assertEquals(2, count("SELECT count(*) FROM notifications WHERE channel = 'PUSH'"));
        assertEquals(2, sender.delivered.size());
        assertEquals(2, count("SELECT count(*) FROM push_delivery_receipts"));
    }

    @Test
    void expiredSubscriptionIsRemovedAfter404And410() {
        String first = "https://fcm.googleapis.com/fcm/send/first";
        String second = "https://fcm.googleapis.com/fcm/send/second";
        subscribe(first);
        subscribe(second);
        sender.statuses.put(first, 404);
        sender.statuses.put(second, 410);

        dispatcher.dispatch(event("sos:expired:initial", NotificationType.SOS_ALERT));

        assertEquals(0, count("SELECT count(*) FROM push_subscriptions"));
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel='PUSH' AND delivery_status='SENT'"));
    }

    @Test
    void retryDoesNotDuplicateAlreadyDeliveredDevice() {
        String first = "https://fcm.googleapis.com/fcm/send/first";
        String second = "https://fcm.googleapis.com/fcm/send/second";
        subscribe(first);
        subscribe(second);
        sender.statuses.put(second, 503);

        dispatcher.dispatch(event("sos:retry:initial", NotificationType.SOS_ALERT));

        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel='PUSH' AND delivery_status='PENDING'"));
        assertEquals(1, count("SELECT count(*) FROM push_delivery_receipts"));
        sender.statuses.remove(second);
        jdbc.update("UPDATE notifications SET next_attempt_at = now() - interval '1 second' WHERE channel='PUSH'");
        delivery.deliverPending();

        assertEquals(1L, sender.delivered.stream().filter(first::equals).count());
        assertEquals(2L, sender.delivered.stream().filter(second::equals).count());
        assertEquals(1, count("SELECT count(*) FROM notifications WHERE channel='PUSH' AND delivery_status='SENT'"));
    }

    @Test
    void cannotReplaceAnotherUsersSubscription() {
        String endpoint = "https://fcm.googleapis.com/fcm/send/owned";
        subscribe(endpoint);
        UUID stranger = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, name, time_zone, accepted_terms_at)
                VALUES (?, 'stranger@example.org', 'unused', 'Other', 'Europe/Moscow', now())
                """, stranger);
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> subscriptions.subscribe(stranger, request(endpoint)));
        assertEquals(1, count("SELECT count(*) FROM push_subscriptions WHERE user_id = '" + owner + "'"));
    }

    private void subscribe(String endpoint) {
        subscriptions.subscribe(owner, request(endpoint));
    }

    private PushSubscriptionRequest request(String endpoint) {
        byte[] key = new byte[65];
        key[0] = 4;
        byte[] auth = new byte[16];
        return new PushSubscriptionRequest(endpoint,
                new PushSubscriptionRequest.Keys(Base64.getUrlEncoder().withoutPadding().encodeToString(key),
                        Base64.getUrlEncoder().withoutPadding().encodeToString(auth)), null);
    }

    private NotificationEvent event(String key, NotificationType type) {
        return new NotificationEvent(key, circleId, owner, type, "Важное событие", "Текст уведомления", null, null);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class StubConfig {
        @Bean
        @Primary
        FakeSender fakeSender() {
            return new FakeSender();
        }
    }

    static class FakeSender implements WebPushSender {
        final List<String> delivered = new ArrayList<>();
        final Map<String, Integer> statuses = new HashMap<>();

        @Override
        public int send(String endpoint, String p256dh, String auth, String message) {
            delivered.add(endpoint);
            return statuses.getOrDefault(endpoint, 201);
        }

        void clear() {
            delivered.clear();
            statuses.clear();
        }
    }
}
