package ru.mipt.carebridge;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpSession;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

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
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.PasswordResetTokenRepository;
import ru.mipt.carebridge.repository.MedicalCardRepository;
import ru.mipt.carebridge.repository.CircleContactRepository;
import ru.mipt.carebridge.service.VerificationTokenService;
import ru.mipt.carebridge.entity.BloodType;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleContact;
import ru.mipt.carebridge.entity.ContactKind;
import ru.mipt.carebridge.entity.MedicalCard;
import ru.mipt.carebridge.entity.User;

import java.util.UUID;
import java.util.Properties;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.ArgumentCaptor;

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

    @Autowired
    private MedicalCardRepository medicalCardRepository;

    @Autowired
    private CircleContactRepository circleContactRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private VerificationTokenService verificationTokenService;

    @MockitoBean
    private JavaMailSender mailSender;

    @BeforeEach
    void cleanDatabase() {
        when(mailSender.createMimeMessage())
                .thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        circleContactRepository.deleteAll();
        medicalCardRepository.deleteAll();
        circleMemberRepository.deleteAll();
        circleRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void medicationsPersistSchedulesAndCanBeUpdatedAndCancelled() throws Exception {
        var registration = register("medication-db@example.com");
        var session = sessionOf(registration);
        var circleId = createCircle(registration, "Family", "Alice");
        String path = "/api/v1/circles/" + circleId + "/medications";

        var created = mockMvc.perform(post(path).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Препарат","form":"TABLET","dosage":"10 мг","mealRelation":"WITH_MEAL",
                                 "schedule":{"asNeeded":false,"times":["07:00","20:00"],"daysOfWeek":[1,7],
                                             "startDate":"2099-01-03","endDate":"2099-02-03"}}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String medicationId = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        String item = path + "/" + medicationId;

        mockMvc.perform(get(item).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schedule.times[1]").value("20:00"))
                .andExpect(jsonPath("$.schedule.daysOfWeek[1]").value(7))
                .andExpect(jsonPath("$.schedule.endDate").value("2099-02-03"));

        mockMvc.perform(put(item).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Препарат","form":"TABLET","dosage":"10 мг","mealRelation":"WITH_MEAL",
                                 "schedule":{"asNeeded":true,"startDate":"2099-01-03"}}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(get(item).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schedule.asNeeded").value(true))
                .andExpect(jsonPath("$.schedule.times").isEmpty())
                .andExpect(jsonPath("$.schedule.daysOfWeek").isEmpty())
                .andExpect(jsonPath("$.nextIntakeAt").doesNotExist());

        mockMvc.perform(delete(item).session(session).with(csrf())).andExpect(status().isNoContent());
        mockMvc.perform(get(item).session(session)).andExpect(status().isNotFound());
        mockMvc.perform(get(path).session(session)).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void calendarEventsFollowContract() throws Exception {
        var registration = register("calendar-contract@example.com");
        var session = sessionOf(registration);
        var circleId = createCircle(registration, "Family", "Alice");
        String path = "/api/v1/circles/" + circleId + "/events";

        // по вторникам в 15:00 по Москве — 12:00 UTC
        var created = mockMvc.perform(post(path).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"VISIT","title":"Олег","date":"2030-03-05","startTime":"15:00",
                                 "endTime":"16:00","location":"Дома","note":"Привезёт продукты",
                                 "recurrence":{"kind":"WEEKLY","daysOfWeek":[2]}}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.date").value("2030-03-05"))
                .andExpect(jsonPath("$.startTime").value("15:00"))
                .andExpect(jsonPath("$.endTime").value("16:00"))
                .andExpect(jsonPath("$.location").value("Дома"))
                .andExpect(jsonPath("$.note").value("Привезёт продукты"))
                .andExpect(jsonPath("$.recurrence.kind").value("WEEKLY"))
                .andExpect(jsonPath("$.recurrence.daysOfWeek[0]").value(2))
                .andExpect(jsonPath("$.createdBy.name").isNotEmpty())
                .andReturn();
        String eventId = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        // без времени окончания — событие без длительности
        mockMvc.perform(post(path).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"DOCTOR_HOME_VISIT","title":"Терапевт","date":"2030-03-06","startTime":"10:00"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.endTime").doesNotExist());

        mockMvc.perform(get(path).param("from", "2030-03-04").param("to", "2030-03-17").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].eventId").value(eventId))
                .andExpect(jsonPath("$[0].date").value("2030-03-05"))
                .andExpect(jsonPath("$[0].startsAt").value("2030-03-05T12:00:00Z"))
                .andExpect(jsonPath("$[0].localStart").value("15:00"))
                .andExpect(jsonPath("$[0].localEnd").value("16:00"))
                .andExpect(jsonPath("$[0].recurring").value(true))
                .andExpect(jsonPath("$[1].kind").value("DOCTOR_HOME_VISIT"))
                .andExpect(jsonPath("$[1].recurring").value(false))
                .andExpect(jsonPath("$[1].localEnd").doesNotExist())
                .andExpect(jsonPath("$[2].date").value("2030-03-12"));

        mockMvc.perform(get(path).param("from", "2030-03-01").param("to", "2030-04-30").session(session))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(path).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"VISIT","title":"Олег","date":"2030-03-05","startTime":"25:00"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dutiesAndShiftsFollowContract() throws Exception {
        var registration = register("duties-contract@example.com");
        var session = sessionOf(registration);
        var circleId = createCircle(registration, "Family", "Alice");
        var membersResult = mockMvc.perform(get("/api/v1/circles/" + circleId + "/members").session(session))
                .andExpect(status().isOk())
                .andReturn();
        String me = com.jayway.jsonpath.JsonPath.read(membersResult.getResponse().getContentAsString(), "$[0].userId");
        String path = "/api/v1/circles/" + circleId + "/duties";

        // по будням 09:00–18:00 по Москве — 06:00–15:00 UTC
        mockMvc.perform(post(path).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberId":"%s","daysOfWeek":[1,2,3,4,5],"startDate":"2030-03-04",
                                 "startTime":"09:00","endTime":"18:00","note":"Ключи у соседки"}
                                """.formatted(me)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.member.id").value(me))
                .andExpect(jsonPath("$.member.name").isNotEmpty())
                .andExpect(jsonPath("$.daysOfWeek.length()").value(5))
                .andExpect(jsonPath("$.startDate").value("2030-03-04"))
                .andExpect(jsonPath("$.startTime").value("09:00"))
                .andExpect(jsonPath("$.note").value("Ключи у соседки"));

        mockMvc.perform(get("/api/v1/circles/" + circleId + "/duty-shifts")
                        .param("from", "2030-03-04").param("to", "2030-03-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].date").value("2030-03-04"))
                .andExpect(jsonPath("$[0].startsAt").value("2030-03-04T06:00:00Z"))
                .andExpect(jsonPath("$[0].localStart").value("09:00"))
                .andExpect(jsonPath("$[0].localEnd").value("18:00"))
                .andExpect(jsonPath("$[0].member.id").value(me));
    }

    @Test
    void diaryPersistsAndReplacesOptionalVitals() throws Exception {
        var registration = register("diary-db@example.com");
        var session = sessionOf(registration);
        var circleId = createCircle(registration, "Family", "Alice");
        String path = "/api/v1/circles/" + circleId + "/diary";

        var created = mockMvc.perform(post(path).session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"После визита","wellbeing":4}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String entryId = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        String item = path + "/" + entryId;

        mockMvc.perform(put(item).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"После визита","wellbeing":5,"vitals":{"systolic":146,"diastolic":90,
                                 "pulse":80,"temperature":36.6,"glucose":5.4,"weight":64.8,"saturation":98}}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get(path).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(entryId))
                .andExpect(jsonPath("$.items[0].kind").value("NOTE"))
                .andExpect(jsonPath("$.items[0].wellbeing").value(5))
                .andExpect(jsonPath("$.items[0].vitals.systolic").value(146))
                .andExpect(jsonPath("$.items[0].vitals.temperature").value(36.6))
                .andExpect(jsonPath("$.items[0].vitals.glucose").value(5.4))
                .andExpect(jsonPath("$.items[0].vitals.weight").value(64.8))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());

        mockMvc.perform(put(item).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"После визита","wellbeing":5}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get(item).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vitals").doesNotExist());

        // вторая запись: по одной на страницу, курсор ведёт к первой
        mockMvc.perform(post(path).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"Вечером"}
                                """))
                .andExpect(status().isCreated());
        var first = mockMvc.perform(get(path).param("limit", "1").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].text").value("Вечером"))
                .andExpect(jsonPath("$.nextCursor").isNotEmpty())
                .andReturn();
        String cursor = com.jayway.jsonpath.JsonPath.read(first.getResponse().getContentAsString(), "$.nextCursor");
        mockMvc.perform(get(path).param("limit", "1").param("cursor", cursor).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(entryId))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());

        mockMvc.perform(delete(item).session(session).with(csrf()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(item).session(session))
                .andExpect(status().isNotFound());
    }

    @Test
    void medicalCardStoresAndReadsPostgresArraysAndEnum() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("medical-card-db@example.com");
        user.setPasswordHash("test");
        user.setName("Test User");
        user.setTimeZone("Europe/Moscow");
        user.setAcceptedTermsAt(java.time.Instant.now());
        user.setCreatedAt(java.time.Instant.now());
        user = userRepository.saveAndFlush(user);

        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName("Family");
        circle.setCareRecipientName("Alice");
        circle.setTimeZone("Europe/Moscow");
        circle.setCreatedBy(user.getId());
        circle.setCreatedAt(java.time.Instant.now());
        circle = circleRepository.saveAndFlush(circle);

        MedicalCard card = new MedicalCard();
        card.setCircleId(circle.getId());
        card.setDiagnoses(java.util.List.of("Гипертония", "Диабет"));
        card.setAllergies(java.util.List.of("Пенициллин"));
        card.setBloodType(BloodType.A_POSITIVE);
        card.setOmsPolicyNumber("1234567890123456");
        card.setNotes("Слуховой аппарат");
        card = medicalCardRepository.saveAndFlush(card);

        MedicalCard reloaded = medicalCardRepository.findById(circle.getId()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(card.getDiagnoses(), reloaded.getDiagnoses());
        org.junit.jupiter.api.Assertions.assertEquals(card.getAllergies(), reloaded.getAllergies());
        org.junit.jupiter.api.Assertions.assertEquals(BloodType.A_POSITIVE, reloaded.getBloodType());
        org.junit.jupiter.api.Assertions.assertEquals("1234567890123456", reloaded.getOmsPolicyNumber());
    }

    @Test
    void contactStoresAndReadsPostgresContactKindEnum() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("contact-db@example.com");
        user.setPasswordHash("test");
        user.setName("Test User");
        user.setTimeZone("Europe/Moscow");
        user.setAcceptedTermsAt(java.time.Instant.now());
        user.setCreatedAt(java.time.Instant.now());
        user = userRepository.saveAndFlush(user);

        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName("Family");
        circle.setCareRecipientName("Alice");
        circle.setTimeZone("Europe/Moscow");
        circle.setCreatedBy(user.getId());
        circle.setCreatedAt(java.time.Instant.now());
        circleRepository.saveAndFlush(circle);

        CircleContact contact = new CircleContact();
        contact.setId(UUID.randomUUID());
        contact.setCircleId(circle.getId());
        contact.setKind(ContactKind.DOCTOR);
        contact.setName("Иванов Иван Иванович");
        contact.setPhone("+74951234567");
        contact.setCreatedAt(java.time.Instant.now());
        circleContactRepository.saveAndFlush(contact);

        CircleContact reloaded = circleContactRepository.findById(contact.getId())
                .orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(ContactKind.DOCTOR, reloaded.getKind());
        org.junit.jupiter.api.Assertions.assertEquals(contact.getName(), reloaded.getName());
        org.junit.jupiter.api.Assertions.assertEquals(contact.getPhone(), reloaded.getPhone());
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
    void passwordResetLinkIsOneTimeAndExpiresInOneHour() throws Exception {
        register("reset@example.com");
        clearInvocations(mailSender);

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "RESET@example.com"}
                                """))
                .andExpect(status().isAccepted());

        var messageCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        String message = (String) messageCaptor.getValue().getContent();
        String token = message.substring(
                        message.indexOf("token=") + "token=".length(),
                        message.indexOf("\n\nСсылка")
                )
                .trim();

        var storedToken = passwordResetTokenRepository.findAll().stream()
                .findFirst()
                .orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(
                storedToken.getExpiresAt().isAfter(
                        java.time.Instant.now().plus(java.time.Duration.ofMinutes(59))
                )
        );
        org.junit.jupiter.api.Assertions.assertEquals(
                verificationTokenService.hashToken(token),
                storedToken.getTokenHash()
        );

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token": "%s", "password": "new-password-123"}
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token": "%s", "password": "another-password-123"}
                                """.formatted(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type")
                        .value("https://carebridge.ru/problems/token-expired"));
    }

    @Test
    void newPasswordWorksAndOldPasswordDoesNotAfterReset() throws Exception {
        register("password-change@example.com");
        clearInvocations(mailSender);
        String token = requestResetToken("password-change@example.com");

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token": "%s", "password": "new-password-123"}
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "password-change@example.com", "password": "password123"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "password-change@example.com", "password": "new-password-123"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void passwordResetExpiresAllExistingSessions() throws Exception {
        MvcResult firstRegistration = register("session-reset@example.com");
        MockHttpSession firstSession = sessionOf(firstRegistration);
        MvcResult secondLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "session-reset@example.com", "password": "password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession secondSession = sessionOf(secondLogin);
        clearInvocations(mailSender);
        String token = requestResetToken("session-reset@example.com");

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token": "%s", "password": "new-password-123"}
                                """.formatted(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/me")
                        .session(firstSession))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/me")
                        .session(secondSession))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forgotPasswordForUnknownEmailReturnsAcceptedWithoutSendingMail()
            throws Exception {
        clearInvocations(mailSender);

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "unknown@example.com"}
                                """))
                .andExpect(status().isAccepted());

        verifyNoInteractions(mailSender);
    }

    @Test
    void unknownPasswordResetTokenReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token": "unknown-token-value-that-is-long-enough", "password": "new-password-123"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void mailFailureDoesNotTurnForgotPasswordIntoServerError()
            throws Exception {
        register("mail-failure@example.com");
        clearInvocations(mailSender);
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(MimeMessage.class));

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "mail-failure@example.com"}
                                """))
                .andExpect(status().isAccepted());
    }

    @Test
    void sixthLoginAttemptReturnsTooManyRequestsWithRetryAfter() throws Exception {
        String email = "rate-limit-login@example.com";
        register(email);

        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .with(csrf())
                            .with(request -> {
                                request.setRemoteAddr("192.0.2.10");
                                return request;
                            })
                            .header("X-Forwarded-For", "192.0.2.10")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"rate-limit-login@example.com","password":"wrong"}
                                    """))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr("192.0.2.10");
                            return request;
                        })
                        .header("X-Forwarded-For", "192.0.2.10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"rate-limit-login@example.com","password":"wrong"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.type")
                        .value("https://carebridge.ru/problems/too-many-requests"));
    }

    @Test
    void interceptorLimitsTheOneHundredAndFirstApiRequest() throws Exception {
        MvcResult registration = register("rate-limit-api@example.com");
        MockHttpSession session = sessionOf(registration);

        for (int request = 0; request < 100; request++) {
            mockMvc.perform(get("/api/v1/me").session(session))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/v1/me").session(session))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.type")
                        .value("https://carebridge.ru/problems/too-many-requests"));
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

    private String requestResetToken(String email) throws Exception {
        clearInvocations(mailSender);
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s"}
                                """.formatted(email)))
                .andExpect(status().isAccepted());

        var messageCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        String message = (String) messageCaptor.getValue().getContent();
        return message.substring(
                        message.indexOf("token=") + "token=".length(),
                        message.indexOf("\n\nСсылка")
                )
                .trim();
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

    @Test
    void listCircleMembersReturnsOwner() throws Exception {
        MvcResult registration = register("members-owner@example.com");
        UUID circleId = createCircle(
                registration,
                "Family",
                "Alice"
        );

        mockMvc.perform(get("/api/v1/circles/{circleId}/members", circleId)
                        .session(sessionOf(registration)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email")
                        .value("members-owner@example.com"))
                .andExpect(jsonPath("$[0].name").value("Test User"))
                .andExpect(jsonPath("$[0].role").value("OWNER"))
                .andExpect(jsonPath("$[0].userId").isNotEmpty())
                .andExpect(jsonPath("$[0].joinedAt").isNotEmpty());
    }

    @Test
    void listCircleMembersForNonMemberReturnsNotFound() throws Exception {
        MvcResult owner = register("members-private-owner@example.com");
        UUID circleId = createCircle(owner, "Private family", "Alice");

        MvcResult otherUser = register("members-outsider@example.com");

        mockMvc.perform(get("/api/v1/circles/{circleId}/members", circleId)
                        .session(sessionOf(otherUser)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void ownerCanUpdateMemberRole() throws Exception {
        MvcResult owner = register("members-role-owner@example.com");
        UUID circleId = createCircle(owner, "Family", "Alice");

        MvcResult member = register("members-role-relative@example.com");

        var memberUser = userRepository
                .findByEmail("members-role-relative@example.com")
                .orElseThrow();

        var membership = new ru.mipt.carebridge.entity.CircleMember();
        membership.setCircleId(circleId);
        membership.setUserId(memberUser.getId());
        membership.setRole(ru.mipt.carebridge.entity.CircleRole.RELATIVE);
        membership.setJoinedAt(java.time.Instant.now());

        circleMemberRepository.saveAndFlush(membership);

        mockMvc.perform(patch(
                        "/api/v1/circles/{circleId}/members/{userId}",
                        circleId,
                        memberUser.getId()
                )
                        .session(sessionOf(owner))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                          "role": "CAREGIVER"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(memberUser.getId().toString()))
                .andExpect(jsonPath("$.role").value("CAREGIVER"));
    }

    @Test
    void regularMemberCannotUpdateMemberRole() throws Exception {
        MvcResult owner = register("members-forbidden-owner@example.com");
        UUID circleId = createCircle(owner, "Family", "Alice");

        MvcResult member = register("members-forbidden-relative@example.com");
        var memberUser = userRepository
                .findByEmail("members-forbidden-relative@example.com")
                .orElseThrow();

        var membership = new ru.mipt.carebridge.entity.CircleMember();
        membership.setCircleId(circleId);
        membership.setUserId(memberUser.getId());
        membership.setRole(ru.mipt.carebridge.entity.CircleRole.RELATIVE);
        membership.setJoinedAt(java.time.Instant.now());
        circleMemberRepository.saveAndFlush(membership);

        mockMvc.perform(patch(
                        "/api/v1/circles/{circleId}/members/{userId}",
                        circleId,
                        memberUser.getId()
                )
                        .session(sessionOf(member))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "role": "CAREGIVER"
                            }
                            """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void memberCanLeaveCircle() throws Exception {
        MvcResult owner = register("members-leave-owner@example.com");
        UUID circleId = createCircle(owner, "Family", "Alice");

        MvcResult member = register("members-leave-relative@example.com");
        var memberUser = userRepository
                .findByEmail("members-leave-relative@example.com")
                .orElseThrow();

        var membership = new ru.mipt.carebridge.entity.CircleMember();
        membership.setCircleId(circleId);
        membership.setUserId(memberUser.getId());
        membership.setRole(ru.mipt.carebridge.entity.CircleRole.RELATIVE);
        membership.setJoinedAt(java.time.Instant.now());

        circleMemberRepository.saveAndFlush(membership);

        mockMvc.perform(delete(
                        "/api/v1/circles/{circleId}/members/{userId}",
                        circleId,
                        memberUser.getId()
                )
                        .session(sessionOf(member))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        org.junit.jupiter.api.Assertions.assertFalse(
                circleMemberRepository.existsByCircleIdAndUserId(
                        circleId,
                        memberUser.getId()
                )
        );
    }

    @Test
    void ownerCannotLeaveCircle() throws Exception {
        MvcResult owner = register("members-owner-cannot-leave@example.com");
        UUID circleId = createCircle(owner, "Family", "Alice");

        var ownerUser = userRepository
                .findByEmail("members-owner-cannot-leave@example.com")
                .orElseThrow();

        mockMvc.perform(delete(
                        "/api/v1/circles/{circleId}/members/{userId}",
                        circleId,
                        ownerUser.getId()
                )
                        .session(sessionOf(owner))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.status").value(409));

        org.junit.jupiter.api.Assertions.assertTrue(
                circleMemberRepository.existsByCircleIdAndUserId(
                        circleId,
                        ownerUser.getId()
                )
        );
    }

    @Test
    void ownerCanRemoveAnotherMember() throws Exception {
        MvcResult owner = register("members-remove-owner@example.com");
        UUID circleId = createCircle(owner, "Family", "Alice");

        register("members-remove-relative@example.com");
        var memberUser = userRepository
                .findByEmail("members-remove-relative@example.com")
                .orElseThrow();

        var membership = new ru.mipt.carebridge.entity.CircleMember();
        membership.setCircleId(circleId);
        membership.setUserId(memberUser.getId());
        membership.setRole(ru.mipt.carebridge.entity.CircleRole.RELATIVE);
        membership.setJoinedAt(java.time.Instant.now());
        circleMemberRepository.saveAndFlush(membership);

        mockMvc.perform(delete(
                        "/api/v1/circles/{circleId}/members/{userId}",
                        circleId,
                        memberUser.getId()
                )
                        .session(sessionOf(owner))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        org.junit.jupiter.api.Assertions.assertFalse(
                circleMemberRepository.existsByCircleIdAndUserId(
                        circleId,
                        memberUser.getId()
                )
        );
    }
    @Test
    void ownerCanTransferOwnership() throws Exception {
        MvcResult owner = register("members-transfer-owner@example.com");
        UUID circleId = createCircle(owner, "Family", "Alice");

        register("members-transfer-relative@example.com");
        var newOwner = userRepository
                .findByEmail("members-transfer-relative@example.com")
                .orElseThrow();

        var membership = new ru.mipt.carebridge.entity.CircleMember();
        membership.setCircleId(circleId);
        membership.setUserId(newOwner.getId());
        membership.setRole(ru.mipt.carebridge.entity.CircleRole.RELATIVE);
        membership.setJoinedAt(java.time.Instant.now());
        circleMemberRepository.saveAndFlush(membership);

        mockMvc.perform(put(
                        "/api/v1/circles/{circleId}/owner",
                        circleId
                )
                        .session(sessionOf(owner))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "userId": "%s"
                            }
                            """.formatted(newOwner.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.userId == '%s')].role"
                        .formatted(newOwner.getId())).value(
                        org.hamcrest.Matchers.contains("OWNER")
                ));

        var oldOwner = userRepository
                .findByEmail("members-transfer-owner@example.com")
                .orElseThrow();

        org.junit.jupiter.api.Assertions.assertEquals(
                ru.mipt.carebridge.entity.CircleRole.RELATIVE,
                circleMemberRepository
                        .findByCircleIdAndUserId(circleId, oldOwner.getId())
                        .orElseThrow()
                        .getRole()
        );

        org.junit.jupiter.api.Assertions.assertEquals(
                ru.mipt.carebridge.entity.CircleRole.OWNER,
                circleMemberRepository
                        .findByCircleIdAndUserId(circleId, newOwner.getId())
                        .orElseThrow()
                        .getRole()
        );

        org.junit.jupiter.api.Assertions.assertEquals(
                1,
                circleMemberRepository.findAllByCircleId(circleId).stream()
                        .filter(member ->
                                member.getRole() == ru.mipt.carebridge.entity.CircleRole.OWNER)
                        .count()
        );
    }

    @Test
    void regularMemberCannotTransferOwnership() throws Exception {
        MvcResult owner = register("transfer-forbidden-owner@example.com");
        UUID circleId = createCircle(owner, "Family", "Alice");

        MvcResult member = register("transfer-forbidden-member@example.com");
        var memberUser = userRepository
                .findByEmail("transfer-forbidden-member@example.com")
                .orElseThrow();

        var membership = new ru.mipt.carebridge.entity.CircleMember();
        membership.setCircleId(circleId);
        membership.setUserId(memberUser.getId());
        membership.setRole(ru.mipt.carebridge.entity.CircleRole.RELATIVE);
        membership.setJoinedAt(java.time.Instant.now());
        circleMemberRepository.saveAndFlush(membership);

        mockMvc.perform(put(
                        "/api/v1/circles/{circleId}/owner",
                        circleId
                )
                        .session(sessionOf(member))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "userId": "%s"
                            }
                            """.formatted(memberUser.getId())))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_PROBLEM_JSON
                ))
                .andExpect(jsonPath("$.status").value(403));

        var oldOwner = userRepository
                .findByEmail("transfer-forbidden-owner@example.com")
                .orElseThrow();

        org.junit.jupiter.api.Assertions.assertEquals(
                ru.mipt.carebridge.entity.CircleRole.OWNER,
                circleMemberRepository
                        .findByCircleIdAndUserId(circleId, oldOwner.getId())
                        .orElseThrow()
                        .getRole()
        );

        org.junit.jupiter.api.Assertions.assertEquals(
                ru.mipt.carebridge.entity.CircleRole.RELATIVE,
                circleMemberRepository
                        .findByCircleIdAndUserId(circleId, memberUser.getId())
                        .orElseThrow()
                        .getRole()
        );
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
