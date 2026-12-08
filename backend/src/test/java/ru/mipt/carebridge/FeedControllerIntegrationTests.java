package ru.mipt.carebridge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class FeedControllerIntegrationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;

    private UUID circleId;
    private UUID ownerId;
    private String ownerEmail;
    private String feedUrl;

    @BeforeEach
    void setUp() {
        ownerId = UUID.randomUUID();
        ownerEmail = ownerId + "@example.test";
        circleId = createCircle(ownerId);
        feedUrl = "/api/v1/circles/" + circleId + "/feed";
    }

    @Test
    void pagesAcrossFiveTypesAndTaskActionsWithoutGapsOrDuplicates() throws Exception {
        var ids = createEvents(circleId, ownerId);
        UUID foreignOwner = UUID.randomUUID();
        createEvents(createCircle(foreignOwner), foreignOwner);

        String taskUrl = "/api/v1/circles/" + circleId + "/tasks/" + ids.task();
        mvc.perform(post(taskUrl + "/claim").with(user(ownerEmail)).with(csrf()))
                .andExpect(status().isOk());
        mvc.perform(post(taskUrl + "/complete").with(user(ownerEmail)).with(csrf()))
                .andExpect(status().isOk());

        List<JsonNode> items = new ArrayList<>();
        String cursor = null;
        for (int pageIndex = 0; pageIndex < 4; pageIndex++) {
            var request = get(feedUrl).with(user(ownerEmail)).param("limit", "2");
            if (cursor != null) {
                request.param("cursor", cursor);
            }
            var response = mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse();
            JsonNode page = mapper.readTree(response.getContentAsByteArray());
            assertEquals(pageIndex == 3 ? 1 : 2, page.path("items").size());
            page.path("items").forEach(items::add);
            cursor = page.path("nextCursor").asText(null);
            if (pageIndex < 3) {
                assertNotNull(cursor);
            }
        }
        assertNull(cursor);
        assertEquals(List.of(
                "TASK:" + ids.task() + ":COMPLETED", "TASK:" + ids.task() + ":TAKEN",
                "SOS:" + ids.alert(), "VISIT:" + ids.visit(), "TASK:" + ids.task() + ":CREATED",
                "INTAKE:" + ids.intake(), "DIARY:" + ids.diary()
        ), items.stream().map(item -> item.path("id").asText()).toList());
        assertEquals(List.of("TASK", "TASK", "SOS", "VISIT", "TASK", "INTAKE", "DIARY"),
                items.stream().map(item -> item.path("type").asText()).toList());
        assertEquals(List.of(ids.task(), ids.task(), ids.alert(), ids.visit(), ids.task(), ids.intake(), ids.diary()),
                items.stream().map(item -> UUID.fromString(item.path(switch (item.path("type").asText()) {
                    case "TASK" -> "taskId";
                    case "SOS" -> "alertId";
                    case "VISIT" -> "eventId";
                    case "INTAKE" -> "intakeId";
                    default -> "entryId";
                }).asText())).toList());
        assertEquals(ownerId.toString(), items.getFirst().path("actor").path("id").asText());
        assertFalse(items.get(3).has("actor"));
        assertEquals("2025-01-01T10:00:00Z", items.getLast().path("occurredAt").asText());
    }

    @Test
    void rejectsAccessToAnotherCircleAndValidatesPagination() throws Exception {
        UUID foreignCircle = createCircle(UUID.randomUUID());
        mvc.perform(get("/api/v1/circles/{circleId}/feed", foreignCircle).with(user(ownerEmail)))
                .andExpect(status().isNotFound());
        mvc.perform(get(feedUrl))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(feedUrl).param("limit", "101").with(user(ownerEmail)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(feedUrl).param("cursor", "broken").with(user(ownerEmail)))
                .andExpect(status().isBadRequest());
        mvc.perform(get(feedUrl).with(user(ownerEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.nextCursor").doesNotExist());
    }

    @Test
    void includesOnlyOccurrencesThatHaveStarted() throws Exception {
        UUID visit = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO events (id, circle_id, created_by, title, kind, start_at, end_at,
                                    recurrence_type, recurrence_days, recurrence_until)
                VALUES (?, ?, ?, 'Визит', 'VISIT', '2025-01-05T10:00:00Z', '2025-01-05T10:00:00Z',
                        'WEEKLY', 'MONDAY', '2025-01-14'),
                       (?, ?, ?, 'Будущий визит', 'VISIT', now() + interval '1 day', now() + interval '1 day',
                        NULL, NULL, NULL)
                """, visit, circleId, ownerId, UUID.randomUUID(), circleId, ownerId);

        mvc.perform(get(feedUrl).with(user(ownerEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].eventId").value(visit.toString()))
                .andExpect(jsonPath("$.items[0].occurredAt").value("2025-01-13T10:00:00Z"))
                .andExpect(jsonPath("$.items[1].eventId").value(visit.toString()))
                .andExpect(jsonPath("$.items[1].occurredAt").value("2025-01-06T10:00:00Z"));
    }

    private UUID createCircle(UUID userId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, name, accepted_terms_at)
                VALUES (?, ?, 'unused', 'Анна', now())
                """, userId, userId + "@example.test");
        jdbc.update("""
                INSERT INTO circles (id, name, care_recipient_name, address, created_by)
                VALUES (?, 'Семья', 'Мама', 'ул. Лесная, 5', ?)
                """, id, userId);
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'OWNER')",
                id, userId);
        return id;
    }

    private EventIds createEvents(UUID circleId, UUID userId) {
        UUID medication = UUID.randomUUID();
        UUID intake = UUID.randomUUID();
        UUID diary = UUID.randomUUID();
        UUID visit = UUID.randomUUID();
        UUID task = UUID.randomUUID();
        UUID alert = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO medications (id, circle_id, name, form, dosage, meal_relation, created_at)
                VALUES (?, ?, 'Лекарство', 'TABLET', '1 мг', 'ANY', now())
                """, medication, circleId);
        jdbc.update("""
                INSERT INTO intakes (id, circle_id, medication_id, scheduled_at, status, marked_at, marked_by)
                VALUES (?, ?, ?, '2025-01-01T09:00:00Z', 'TAKEN', '2025-01-01T10:00:00Z', ?),
                       (?, ?, ?, '2025-01-01T11:00:00Z', 'SCHEDULED', NULL, NULL)
                """, intake, circleId, medication, userId, UUID.randomUUID(), circleId, medication);
        jdbc.update("""
                INSERT INTO diary_entries (id, circle_id, author_id, created_at, mood)
                VALUES (?, ?, ?, '2025-01-01T10:00:00Z', 4)
                """, diary, circleId, userId);
        jdbc.update("""
                INSERT INTO events (id, circle_id, created_by, title, kind, start_at, end_at)
                VALUES (?, ?, ?, 'Визит', 'VISIT', '2025-01-01T10:00:00Z', '2025-01-01T10:00:00Z')
                """, visit, circleId, userId);
        jdbc.update("""
                INSERT INTO tasks (id, circle_id, title, category, status, created_by, created_at)
                VALUES (?, ?, 'Купить продукты', 'SHOPPING', 'OPEN', ?, '2025-01-01T10:00:00Z')
                """, task, circleId, userId);
        jdbc.update("""
                INSERT INTO sos_alerts (id, circle_id, created_by, created_at, idempotency_key)
                VALUES (?, ?, ?, '2025-01-01T10:01:00Z', ?)
                """, alert, circleId, userId, UUID.randomUUID());
        return new EventIds(intake, diary, visit, task, alert);
    }

    private record EventIds(UUID intake, UUID diary, UUID visit, UUID task, UUID alert) {}
}
