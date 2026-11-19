package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.mipt.carebridge.controller.MedicationController;
import ru.mipt.carebridge.dto.MedicationRequest;
import ru.mipt.carebridge.dto.MedicationSchedule;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.MealRelation;
import ru.mipt.carebridge.entity.Medication;
import ru.mipt.carebridge.entity.MedicationForm;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.MedicationRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.AuthService;
import ru.mipt.carebridge.service.GarageStorageService;
import ru.mipt.carebridge.service.MedicationService;
import ru.mipt.carebridge.service.PermissionMatrix;
import ru.mipt.carebridge.service.RateLimitService;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(MedicationController.class)
@Import({MedicationService.class, PermissionMatrix.class})
class MedicationControllerTests {
    private static final String EMAIL = "relative@example.com";
    private static final String MEDICATION = """
            {"name":"Препарат","form":"TABLET","dosage":"10 мг","mealRelation":"WITH_MEAL","schedule":%s}
            """;
    private static final String WEEKLY = """
            {"asNeeded":false,"times":["07:00"],"daysOfWeek":[7],"startDate":"2099-01-03"}
            """;

    @Autowired MockMvc mvc;

    @MockitoBean MedicationRepository medications;
    @MockitoBean CircleRepository circles;
    @MockitoBean CircleMemberRepository members;
    @MockitoBean UserRepository users;
    @MockitoBean GarageStorageService storage;
    @MockitoBean AuthService authService;
    @MockitoBean RateLimitService rateLimitService;

    private final UUID circleId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final String path = "/api/v1/circles/" + circleId + "/medications";

    @BeforeEach
    void setUp() {
        User currentUser = new User();
        currentUser.setId(userId);
        currentUser.setTimeZone("America/Los_Angeles");
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(currentUser));
        Circle circle = new Circle();
        circle.setTimeZone("Europe/Berlin");
        when(circles.findById(circleId)).thenReturn(Optional.of(circle));
        when(medications.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void relativeCreatesWeeklyCourseAndAsNeededSchedules() throws Exception {
        allow(CircleRole.RELATIVE);
        mvc.perform(post(path).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(MEDICATION.formatted(WEEKLY)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.schedule.times[0]").value("07:00"))
                .andExpect(jsonPath("$.schedule.daysOfWeek[0]").value(7))
                .andExpect(jsonPath("$.nextIntakeAt").value("2099-01-04T06:00:00Z"));

        mvc.perform(post(path).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(MEDICATION.formatted("""
                                {"asNeeded":false,"times":["20:00"],"startDate":"2099-01-03","endDate":"2099-01-04"}
                                """)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.schedule.endDate").value("2099-01-04"))
                .andExpect(jsonPath("$.nextIntakeAt").value("2099-01-03T19:00:00Z"));

        mvc.perform(post(path).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(MEDICATION.formatted("""
                                {"asNeeded":true,"startDate":"2099-01-03"}
                                """)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.schedule.asNeeded").value(true))
                .andExpect(jsonPath("$.nextIntakeAt").doesNotExist());
    }

    @ParameterizedTest
    @EnumSource(value = CircleRole.class, names = {"CAREGIVER", "RECIPIENT"})
    void readOnlyRolesCannotChangeMedicationOrPhoto(CircleRole role) throws Exception {
        allow(role);
        String item = path + "/" + UUID.randomUUID();
        mvc.perform(get(path).with(user(EMAIL))).andExpect(status().isOk());
        mvc.perform(post(path).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(MEDICATION.formatted(WEEKLY))).andExpect(status().isForbidden());
        mvc.perform(put(item).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(MEDICATION.formatted(WEEKLY))).andExpect(status().isForbidden());
        mvc.perform(delete(item).with(user(EMAIL)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(multipart(HttpMethod.PUT, item + "/photo")
                        .file(new MockMultipartFile("file", "box.png", "image/png", new byte[]{1}))
                        .with(user(EMAIL)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete(item + "/photo").with(user(EMAIL)).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(storage);
    }

    @Test
    void ownerCanUploadAndDeletePackagePhoto() throws Exception {
        allow(CircleRole.OWNER);
        var schedule = new MedicationSchedule(true, List.of(), List.of(), LocalDate.parse("2099-01-03"), null);
        var medication = new Medication(circleId, Instant.now(),
                new MedicationRequest("Препарат", MedicationForm.TABLET, "10 мг", null, MealRelation.ANY, null, schedule));
        UUID id = UUID.randomUUID();
        when(medications.findForUpdateByIdAndCircleIdAndCancelledAtIsNull(id, circleId))
                .thenReturn(Optional.of(medication));
        when(medications.findByIdAndCircleIdAndCancelledAtIsNull(id, circleId))
                .thenReturn(Optional.of(medication));
        String key = "circles/" + circleId + "/medications/" + id + "/photo";
        when(storage.signedUrl(key)).thenReturn("https://garage.example/upload", "https://garage.example/read");
        byte[] image = {1, 2, 3};
        String item = path + "/" + id;

        mvc.perform(multipart(HttpMethod.PUT, item + "/photo")
                        .file(new MockMultipartFile("file", "box.png", "image/png", image))
                        .with(user(EMAIL)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value("https://garage.example/upload"));
        verify(storage).put(key, image, "image/png");

        mvc.perform(get(item).with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value("https://garage.example/read"));

        mvc.perform(delete(item + "/photo").with(user(EMAIL)).with(csrf())).andExpect(status().isNoContent());
        verify(storage).delete(key);
        mvc.perform(get(item).with(user(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").doesNotExist());
    }

    @Test
    void nonMemberCannotReadMedications() throws Exception {
        mvc.perform(get(path).with(user(EMAIL))).andExpect(status().isNotFound());
        verifyNoInteractions(medications);
    }

    @Test
    void invalidScheduleIsRejected() throws Exception {
        allow(CircleRole.OWNER);
        mvc.perform(post(path).with(user(EMAIL)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(MEDICATION.formatted("""
                                {"asNeeded":false,"times":[],"startDate":"2099-01-04","endDate":"2099-01-03"}
                                """)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(medications);
    }

    private void allow(CircleRole role) {
        CircleMember member = new CircleMember();
        member.setRole(role);
        when(members.findByCircleIdAndUserId(circleId, userId)).thenReturn(Optional.of(member));
    }
}
