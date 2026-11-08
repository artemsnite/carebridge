package ru.mipt.carebridge;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.mock.web.MockHttpSession;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.CircleRepository;

import java.util.UUID;

/** Проверяет, что контекст поднимается и Flyway применяет миграции к настоящему Postgres. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CareBridgeApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CircleMemberRepository circleMemberRepository;

    @Autowired
    private CircleRepository circleRepository;

    @BeforeEach
    void cleanDatabase() {
        circleMemberRepository.deleteAll();
        circleRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void contextLoads() {
    }

    @Test
    void registerCreatesSessionAndStoresPasswordHash() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("user@example.com", "password123")))
                .andExpect(status().isCreated())
                .andReturn();

        var user = userRepository.findByEmail("user@example.com").orElseThrow();
        org.junit.jupiter.api.Assertions.assertNotEquals(
                "password123",
                user.getPasswordHash()
        );
        org.junit.jupiter.api.Assertions.assertNotNull(
                result.getRequest().getSession(false)
        );
    }

    @Test
    void duplicateEmailReturnsConflict() throws Exception {
        register("user@example.com");

        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("user@example.com", "password456")))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void invalidFieldsReturnBadRequestWithErrors() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "not-an-email",
                                  "password": "short",
                                  "name": "",
                                  "acceptedTerms": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray())
                .andExpect(jsonPath("$.errors").isNotEmpty());
    }

    @Test
    void meWithoutSessionReturnsUnauthorizedProblem() throws Exception {
        mockMvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void meWithSessionReturnsProfile() throws Exception {
        MvcResult registration = register("user@example.com");
        HttpSession session = registration.getRequest().getSession(false);

        mockMvc.perform(get("/api/v1/me").session((MockHttpSession) session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    @Test
    void mutatingRequestWithoutCsrfTokenIsForbiddenProblem() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("user@example.com", "password123")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void createCircleReturnsCreatedAndOwnerRole() throws Exception {
        MvcResult registration = register("circle-owner@example.com");

        mockMvc.perform(post("/api/v1/circles")
                        .session(sessionOf(registration))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(circleJson("Family", "Alice")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.role").value("OWNER"));
    }

    @Test
    void createCircleStoresCircleAndOwnerMembership() throws Exception {
        MvcResult registration = register("circle-storage@example.com");

        MvcResult result = mockMvc.perform(post("/api/v1/circles")
                        .session(sessionOf(registration))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(circleJson("Family", "Alice")))
                .andExpect(status().isCreated())
                .andReturn();

        String circleId = com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.id"
        );
        var circle = circleRepository.findById(
                java.util.UUID.fromString(circleId)
        ).orElseThrow();
        var user = userRepository
                .findByEmail("circle-storage@example.com")
                .orElseThrow();
        var membership = circleMemberRepository.findById(
                new ru.mipt.carebridge.entity.CircleMemberId(
                        circle.getId(),
                        user.getId()
                )
        ).orElseThrow();

        org.junit.jupiter.api.Assertions.assertEquals("Family", circle.getName());
        org.junit.jupiter.api.Assertions.assertEquals(
                ru.mipt.carebridge.entity.CircleRole.OWNER,
                membership.getRole()
        );
    }

    @Test
    void createCircleUsesUserTimeZoneWhenRequestOmitsIt() throws Exception {
        MvcResult registration = register(
                "circle-time-zone@example.com",
                "Europe/Berlin"
        );

        mockMvc.perform(post("/api/v1/circles")
                        .session(sessionOf(registration))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(circleJsonWithoutTimeZone("Family", "Alice")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeZone").value("Europe/Berlin"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.NullAndEmptySource
    void createCircleRejectsBlankNameOrCareRecipientName(
            String invalidValue
    ) throws Exception {
        MvcResult registration = register("circle-validation@example.com");

        mockMvc.perform(post("/api/v1/circles")
                        .session(sessionOf(registration))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(circleJson(invalidValue, "Alice")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/circles")
                        .session(sessionOf(registration))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(circleJson("Family", invalidValue)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createCircleWithoutSessionReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/circles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(circleJson("Family", "Alice")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createCircleWithoutCsrfTokenReturnsForbidden() throws Exception {
        MvcResult registration = register("circle-csrf@example.com");

        mockMvc.perform(post("/api/v1/circles")
                        .session(sessionOf(registration))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(circleJson("Family", "Alice")))
                .andExpect(status().isForbidden());
    }

    @Test
    void listCirclesWithoutSessionReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/circles"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listCirclesReturnsOnlyCurrentUsersCircles() throws Exception {
        MvcResult firstUser = register("circle-list-owner@example.com");
        createCircle(firstUser, "Visible circle", "Alice");

        MvcResult secondUser = register("circle-list-other@example.com");
        createCircle(secondUser, "Hidden circle", "Bob");

        mockMvc.perform(get("/api/v1/circles")
                        .session(sessionOf(firstUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[?(@.name == 'Visible circle')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name == 'Hidden circle')]").isEmpty());
    }

    @Test
    void getSosAlertsForCircleWithoutMembershipReturnsNotFound() throws Exception {
        MvcResult owner = register("sos-access-owner@example.com");
        UUID circleId = createCircle(owner, "Private circle", "Alice");
        MvcResult otherUser = register("sos-access-other@example.com");

        mockMvc.perform(get("/api/v1/circles/{circleId}/sos", circleId)
                        .session(sessionOf(otherUser)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void createSosAlertForCircleWithoutMembershipReturnsNotFound()
            throws Exception {
        MvcResult owner = register("sos-create-access-owner@example.com");
        UUID circleId = createCircle(owner, "Private circle", "Alice");
        MvcResult otherUser = register("sos-create-access-other@example.com");

        mockMvc.perform(post("/api/v1/circles/{circleId}/sos", circleId)
                        .session(sessionOf(otherUser))
                        .with(csrf())
                        .header("Idempotency-Key", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.status").value(404));
    }

    private MvcResult register(String email) throws Exception {
        return register(email, "Europe/Moscow");
    }

    private MvcResult register(String email, String timeZone) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, "password123", timeZone)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String registerJson(String email, String password) {
        return registerJson(email, password, "Europe/Moscow");
    }

    private String registerJson(
            String email,
            String password,
            String timeZone
    ) {
        return """
                {
                  "email": "%s",
                  "password": "%s",
                  "name": "Test User",
                  "timeZone": "%s",
                  "acceptedTerms": true
                }
                """.formatted(email, password, timeZone);
    }

    private UUID createCircle(
            MvcResult registration,
            String name,
            String careRecipientName
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/circles")
                        .session(sessionOf(registration))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(circleJson(name, careRecipientName)))
                .andExpect(status().isCreated())
                .andReturn();

        return UUID.fromString(com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.id"
        ));
    }

    private MockHttpSession sessionOf(MvcResult result) {
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String circleJson(String name, String careRecipientName) {
        return """
                {
                  "name": %s,
                  "careRecipientName": %s,
                  "timeZone": "Europe/Moscow"
                }
                """.formatted(jsonValue(name), jsonValue(careRecipientName));
    }

    private String circleJsonWithoutTimeZone(
            String name,
            String careRecipientName
    ) {
        return """
                {
                  "name": %s,
                  "careRecipientName": %s
                }
                """.formatted(jsonValue(name), jsonValue(careRecipientName));
    }

    private String jsonValue(String value) {
        return value == null ? "null" : "\"%s\"".formatted(value);
    }

    private void addCircleMember(
            UUID circleId,
            String email,
            ru.mipt.carebridge.entity.CircleRole role
    ) {
        var user = userRepository.findByEmail(email.toLowerCase())
                .orElseThrow();

        var member = new ru.mipt.carebridge.entity.CircleMember();
        member.setCircleId(circleId);
        member.setUserId(user.getId());
        member.setRole(role);
        member.setJoinedAt(java.time.Instant.now());

        circleMemberRepository.saveAndFlush(member);
    }

    @Test
    void relativeCanUpdateCircle() throws Exception {
        var owner = register("owner-circle@example.com");
        var relative = register("relative-circle@example.com");

        UUID circleId = createCircle(owner, "Family", "Alex");

        addCircleMember(
                circleId,
                "relative-circle@example.com",
                ru.mipt.carebridge.entity.CircleRole.RELATIVE
        );

        mockMvc.perform(patch("/api/v1/circles/{circleId}", circleId)
                        .session(sessionOf(relative))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "name": "Updated family"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated family"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(
            value = ru.mipt.carebridge.entity.CircleRole.class,
            names = {"CAREGIVER", "RECIPIENT"}
    )
    void caregiverAndRecipientCannotUpdateCircle(
            ru.mipt.carebridge.entity.CircleRole role
    ) throws Exception {
        var owner = register("owner-" + role + "@example.com");
        var member = register("member-" + role + "@example.com");

        UUID circleId = createCircle(owner, "Family", "Alex");

        addCircleMember(
                circleId,
                "member-" + role + "@example.com",
                role
        );

        mockMvc.perform(patch("/api/v1/circles/{circleId}", circleId)
                        .session(sessionOf(member))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "name": "Updated family"
                            }
                            """))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonMemberCannotGetOrUpdateCircle() throws Exception {
        var owner = register("private-owner@example.com");
        var otherUser = register("private-other@example.com");

        UUID circleId = createCircle(owner, "Private family", "Alex");

        mockMvc.perform(get("/api/v1/circles/{circleId}", circleId)
                        .session(sessionOf(otherUser)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(patch("/api/v1/circles/{circleId}", circleId)
                        .session(sessionOf(otherUser))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "name": "Hacked name"
                            }
                            """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void invalidTimeZoneReturnsBadRequest() throws Exception {
        var owner = register("timezone-owner@example.com");
        UUID circleId = createCircle(owner, "Family", "Alex");

        mockMvc.perform(patch("/api/v1/circles/{circleId}", circleId)
                        .session(sessionOf(owner))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "timeZone": "Invalid/TimeZone"
                            }
                            """))
                .andExpect(status().isBadRequest());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"", "   "})
    void updateCircleRejectsBlankNames(String invalidValue) throws Exception {
        var owner = register("blank-name-owner@example.com");
        UUID circleId = createCircle(owner, "Family", "Alex");

        mockMvc.perform(patch("/api/v1/circles/{circleId}", circleId)
                        .session(sessionOf(owner))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "name": %s
                            }
                            """.formatted(jsonValue(invalidValue))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/circles/{circleId}", circleId)
                        .session(sessionOf(owner))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "careRecipientName": %s
                            }
                            """.formatted(jsonValue(invalidValue))))
                .andExpect(status().isBadRequest());
    }
}
