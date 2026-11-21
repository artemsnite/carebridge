package ru.mipt.carebridge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class NotificationControllerTests {

    private static final String INBOX = "/api/v1/me/notifications";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Test
    void listAndCountAgreeAcrossPagesAndAfterMarkingRead() throws Exception {
        var email = "inbox@example.com";
        var recipient = createUser(email);
        var circle = createCircle(recipient);
        var anotherCircle = createCircle(recipient);
        var first = new UUID(0, 2);
        var second = new UUID(0, 1);
        insertNotification(first, recipient, circle, "APP", "first");
        insertNotification(second, recipient, anotherCircle, "APP", "second");
        var telegram = UUID.randomUUID();
        insertNotification(telegram, recipient, circle, "TELEGRAM", "first");

        var response = mvc.perform(get(INBOX).with(user(email))
                        .param("limit", "1").param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(first.toString()))
                .andExpect(jsonPath("$.items[0].readAt").doesNotExist())
                .andExpect(jsonPath("$.unreadCount").value(2))
                .andReturn().getResponse();
        var cursor = new ObjectMapper().readTree(response.getContentAsString()).get("nextCursor").asText();
        mvc.perform(get(INBOX).with(user(email)).param("limit", "1")
                        .param("unreadOnly", "true").param("cursor", cursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(second.toString()))
                .andExpect(jsonPath("$.items[0].circleId").value(anotherCircle.toString()))
                .andExpect(jsonPath("$.nextCursor").doesNotExist())
                .andExpect(jsonPath("$.unreadCount").value(2));
        expectCount(email, 2);

        markRead(email, """
                {"ids":["%s","%s"]}
                """.formatted(first, UUID.randomUUID())).andExpect(status().isNoContent());
        expectCount(email, 1);
        mvc.perform(get(INBOX).with(user(email)).param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(second.toString()))
                .andExpect(jsonPath("$.unreadCount").value(1));

        var readAt = readTimestamp(first);
        markRead(email, """
                {"all":true}
                """).andExpect(status().isNoContent());
        assertEquals(readAt, readTimestamp(first));
        assertNull(readTimestamp(telegram));
        expectCount(email, 0);
        mvc.perform(get(INBOX).with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].readAt").isString())
                .andExpect(jsonPath("$.items[1].readAt").isString())
                .andExpect(jsonPath("$.unreadCount").value(0));
    }

    @Test
    void anotherUsersNotificationCannotBeListedCountedOrMarkedRead() throws Exception {
        var ownerEmail = "notification-owner@example.com";
        var otherEmail = "notification-relative@example.com";
        var owner = createUser(ownerEmail);
        var other = createUser(otherEmail);
        var circle = createCircle(owner);
        jdbc.sql("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'RELATIVE')")
                .params(circle, other).update();
        var notification = UUID.randomUUID();
        insertNotification(notification, owner, circle, "APP", "private");

        mvc.perform(get(INBOX).with(user(otherEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.unreadCount").value(0));
        expectCount(otherEmail, 0);

        markRead(otherEmail, """
                {"ids":["%s"]}
                """.formatted(notification)).andExpect(status().isNoContent());
        markRead(otherEmail, """
                {"all":true}
                """).andExpect(status().isNoContent());

        expectCount(ownerEmail, 1);
        mvc.perform(get(INBOX).with(user(ownerEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(notification.toString()))
                .andExpect(jsonPath("$.items[0].readAt").doesNotExist());
    }

    @Test
    void rejectsAnonymousRequestsAndInvalidReadSelection() throws Exception {
        mvc.perform(get(INBOX)).andExpect(status().isUnauthorized());
        mvc.perform(get(INBOX + "/unread-count")).andExpect(status().isUnauthorized());
        mvc.perform(post(INBOX + "/read").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"all\":true}")).andExpect(status().isUnauthorized());
        var email = "notification-validation@example.com";
        mvc.perform(post(INBOX + "/read").with(user(email)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"all\":true}")).andExpect(status().isForbidden());
        for (String body : new String[]{"{}", "{\"ids\":[]}", "{\"ids\":[null]}",
                "{\"all\":true,\"ids\":[\"%s\"]}".formatted(UUID.randomUUID())}) {
            markRead(email, body).andExpect(status().isBadRequest());
        }
    }

    @Test
    void invalidListParametersReturnProblemDetails() throws Exception {
        var email = "notification-validation@example.com";
        for (String limit : new String[]{"0", "101", "invalid"}) {
            mvc.perform(get(INBOX).with(user(email)).param("limit", limit))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400));
        }
        mvc.perform(get(INBOX).with(user(email)).param("cursor", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Некорректный курсор"));
    }

    private ResultActions markRead(String email, String body) throws Exception {
        return mvc.perform(post(INBOX + "/read").with(user(email)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectCount(String email, int count) throws Exception {
        mvc.perform(get(INBOX + "/unread-count").with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(count));
    }

    private UUID createUser(String email) {
        var id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO users (id, email, password_hash, name, accepted_terms_at)
                VALUES (?, ?, 'unused', 'User', now())
                """).params(id, email).update();
        return id;
    }

    private UUID createCircle(UUID owner) {
        var id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO circles (id, name, care_recipient_name, created_by)
                VALUES (?, 'Family', 'Recipient', ?)
                """).params(id, owner).update();
        jdbc.sql("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'OWNER')")
                .params(id, owner).update();
        return id;
    }

    private void insertNotification(UUID id, UUID recipient, UUID circle, String channel, String eventKey) {
        jdbc.sql("""
                INSERT INTO notifications (id, recipient_id, circle_id, channel, event_key, type, title, created_at,
                                           delivery_status)
                VALUES (?, ?, ?, ?, ?, 'MEMBER_JOINED', 'Новый участник', '2026-11-19T10:00:00Z', ?)
                """).params(id, recipient, circle, channel, eventKey,
                        "APP".equals(channel) ? "SENT" : "SKIPPED").update();
    }

    private String readTimestamp(UUID id) {
        return jdbc.sql("SELECT read_at::text FROM notifications WHERE id = ?")
                .param(id).query(String.class).optional().orElse(null);
    }
}
