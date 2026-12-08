package ru.mipt.carebridge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.mipt.carebridge.service.GarageStorageService;

import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class TaskControllerIntegrationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;

    @MockitoBean GarageStorageService storage;

    private String tasksUrl;
    private String ownerEmail;
    private String relativeEmail;
    private UUID relativeId;

    @BeforeEach
    void setUp() {
        UUID circleId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        relativeId = UUID.randomUUID();
        ownerEmail = ownerId + "@example.test";
        relativeEmail = relativeId + "@example.test";
        createUser(ownerId, ownerEmail, "Анна");
        createUser(relativeId, relativeEmail, "Олег");
        jdbc.update("""
                INSERT INTO circles (id, name, care_recipient_name, address, created_by)
                VALUES (?, 'Семья', 'Мама', 'ул. Лесная, 5', ?)
                """, circleId, ownerId);
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'OWNER')",
                circleId, ownerId);
        jdbc.update("INSERT INTO circle_members (circle_id, user_id, role) VALUES (?, ?, 'RELATIVE')",
                circleId, relativeId);
        tasksUrl = "/api/v1/circles/" + circleId + "/tasks";
    }

    @Test
    void concurrentTakesReturnOneWinnerAndIdentifyThatWinnerInConflict() throws Exception {
        String taskUrl = createTask("null");
        CyclicBarrier start = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> take(start, taskUrl, ownerEmail));
            var second = executor.submit(() -> take(start, taskUrl, relativeEmail));
            var ownerResponse = first.get(15, TimeUnit.SECONDS).getResponse();
            var relativeResponse = second.get(15, TimeUnit.SECONDS).getResponse();

            boolean ownerWon = ownerResponse.getStatus() == 200;
            var winner = ownerWon ? ownerResponse : relativeResponse;
            var loser = ownerWon ? relativeResponse : ownerResponse;
            assertEquals(200, winner.getStatus());
            assertEquals(409, loser.getStatus());
            assertEquals(MediaType.APPLICATION_PROBLEM_JSON_VALUE, loser.getContentType());
            JsonNode task = mapper.readTree(winner.getContentAsByteArray());
            JsonNode problem = mapper.readTree(loser.getContentAsByteArray());
            assertEquals("IN_PROGRESS", task.path("status").asText());
            assertEquals(task.path("assignee"), task.path("assignedBy"));
            assertFalse(task.path("takenAt").isMissingNode());
            assertEquals(ownerWon ? "Анна" : "Олег", task.path("assignee").path("name").asText());
            assertEquals(task.path("assignee"), problem.path("assignee"));
            assertTrue(problem.path("detail").asText().contains(task.path("assignee").path("name").asText()));
            assertEquals(task.path("assignee").path("id").asText(), jdbc.queryForObject(
                    "SELECT assignee_id::text FROM tasks WHERE id = ?", String.class,
                    UUID.fromString(task.path("id").asText())));
        }
    }

    @Test
    void onlyAssigneeCanCompleteAndAttachResultPhoto() throws Exception {
        String taskUrl = createTask("\"" + relativeId + "\"");
        mvc.perform(post(taskUrl + "/take").with(user(ownerEmail)).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.assignee.id").value(relativeId.toString()));
        mvc.perform(post(taskUrl + "/complete").with(user(ownerEmail)).with(csrf()))
                .andExpect(status().isForbidden());

        byte[] content = {1, 2, 3};
        var file = new MockMultipartFile("file", "receipt.png", "image/png", content);
        when(storage.signedUrl(anyString())).thenReturn("https://storage.example.test/receipt.png");
        mvc.perform(multipart(HttpMethod.PUT, taskUrl + "/photo").file(file).with(user(ownerEmail)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(multipart(HttpMethod.PUT, taskUrl + "/photo").file(file).with(user(relativeEmail)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.resultPhotoUrl").value("https://storage.example.test/receipt.png"));
        verify(storage).put(startsWith(taskUrl.substring("/api/v1/".length()) + "/"), eq(content), eq("image/png"));
        mvc.perform(post(taskUrl + "/complete").with(user(relativeEmail)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty())
                .andExpect(jsonPath("$.resultPhotoUrl").value("https://storage.example.test/receipt.png"));

        mvc.perform(post(taskUrl + "/complete").with(user(relativeEmail)).with(csrf()))
                .andExpect(status().isConflict());
    }

    @Test
    void assignedTaskNotifiesAssigneeAndCanBeReleased() throws Exception {
        String taskUrl = createTask("\"" + relativeId + "\"");
        mvc.perform(get(taskUrl).with(user(ownerEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.dueDate").value("2027-01-15"))
                .andExpect(jsonPath("$.assignee.name").value("Олег"))
                .andExpect(jsonPath("$.assignedBy.name").value("Анна"))
                .andExpect(jsonPath("$.createdBy.name").value("Анна"));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM notifications
                WHERE recipient_id = ? AND type = 'TASK_ASSIGNED' AND channel = 'APP'
                """, Integer.class, relativeId));

        // отказаться может только исполнитель; открытую задачу нельзя отметить выполненной
        mvc.perform(post(taskUrl + "/release").with(user(ownerEmail)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post(taskUrl + "/release").with(user(relativeEmail)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.assignee").doesNotExist());
        mvc.perform(post(taskUrl + "/complete").with(user(relativeEmail)).with(csrf()))
                .andExpect(status().isConflict());

        // владелец назначает снова, потом снимает исполнителя
        mvc.perform(post(taskUrl + "/assign").with(user(ownerEmail)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assigneeId\":\"" + relativeId + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        mvc.perform(post(taskUrl + "/assign").with(user(ownerEmail)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void onlyAuthorOrOwnerEditsAndListFiltersByStatus() throws Exception {
        String taskUrl = createTask("null");
        String change = """
                {"title":"Купить лекарства","category":"MEDICAL","dueDate":"2027-01-20"}
                """;
        mvc.perform(put(taskUrl).with(user(relativeEmail)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(change))
                .andExpect(status().isForbidden());
        mvc.perform(put(taskUrl).with(user(ownerEmail)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(change))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Купить лекарства"))
                .andExpect(jsonPath("$.dueDate").value("2027-01-20"));

        mvc.perform(get(tasksUrl).param("status", "OPEN").with(user(relativeEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(tasksUrl).param("status", "DONE").with(user(relativeEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(delete(taskUrl).with(user(relativeEmail)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete(taskUrl).with(user(ownerEmail)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get(taskUrl).with(user(ownerEmail)))
                .andExpect(status().isNotFound());
    }

    private MvcResult take(CyclicBarrier start, String taskUrl, String email) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        return mvc.perform(post(taskUrl + "/take").with(user(email)).with(csrf())).andReturn();
    }

    private String createTask(String assigneeId) throws Exception {
        var response = mvc.perform(post(tasksUrl).with(user(ownerEmail)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Купить продукты",
                                  "description": "Сохранить чек",
                                  "dueDate": "2027-01-15",
                                  "category": "SHOPPING",
                                  "assigneeId": %s
                                }
                                """.formatted(assigneeId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse();
        return tasksUrl + "/" + mapper.readTree(response.getContentAsByteArray()).path("id").asText();
    }

    private void createUser(UUID id, String email, String name) {
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, name, accepted_terms_at)
                VALUES (?, ?, 'unused', ?, now())
                """, id, email, name);
    }
}
