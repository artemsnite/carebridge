package ru.mipt.carebridge;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ru.mipt.carebridge.controller.CareRecipientProfileController;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.repository.*;
import ru.mipt.carebridge.service.*;

@WebMvcTest(CareRecipientProfileController.class)
@Import({CareRecipientProfileService.class, PermissionMatrix.class})
class CareRecipientProfileControllerTests {

    @Autowired MockMvc mockMvc;

    @MockitoBean CircleRepository circleRepository;
    @MockitoBean CircleMemberRepository memberRepository;
    @MockitoBean CircleContactRepository contactRepository;
    @MockitoBean MedicalCardRepository medicalCardRepository;
    @MockitoBean UserRepository userRepository;
    @MockitoBean GarageStorageService storage;
    @MockitoBean CircleService circleService;
    @MockitoBean AuthService authService;
    @MockitoBean RateLimitService rateLimitService;

    private final UUID circleId = UUID.randomUUID();
    private final String relative = "relative@example.com";
    private User currentUser;

    @BeforeEach
    void setUp() {
        currentUser = new User();
        currentUser.setId(UUID.randomUUID());
        currentUser.setEmail(relative);
        currentUser.setName("Relative");
        currentUser.setTimeZone("Europe/Moscow");
        currentUser.setCreatedAt(Instant.now());
        when(userRepository.findByEmail(any())).thenReturn(Optional.of(currentUser));
        when(medicalCardRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(contactRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void relativeCanUpdateMedicalCard() throws Exception {
        allow(CircleRole.RELATIVE);

        mockMvc.perform(put("/api/v1/circles/{id}/medical-card", circleId)
                        .with(user(relative)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"diagnoses":["Гипертония"],"allergies":[],"omsPolicyNumber":"1234567890123456"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnoses[0]").value("Гипертония"));
    }

    @Test
    void relativeCanCreateContact() throws Exception {
        allow(CircleRole.RELATIVE);

        mockMvc.perform(post("/api/v1/circles/{id}/contacts", circleId)
                        .with(user(relative)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"DOCTOR","name":"Иванов","phone":"+74951234567"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("DOCTOR"));
    }

    @Test
    void caregiverAndRecipientCannotChangeProfileData() throws Exception {
        for (CircleRole role : new CircleRole[]{CircleRole.CAREGIVER, CircleRole.RECIPIENT}) {
            allow(role);
            mockMvc.perform(put("/api/v1/circles/{id}/medical-card", circleId)
                            .with(user(relative)).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"diagnoses":[],"allergies":[]}
                                    """))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/circles/{id}/contacts", circleId)
                            .with(user(relative)).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"kind":"DOCTOR","name":"Иванов"}
                                    """))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void nonMemberCannotReadMedicalCard() throws Exception {
        when(memberRepository.findByCircleIdAndUserId(circleId, currentUser.getId()))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/circles/{id}/medical-card", circleId)
                        .with(user(relative)))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidOmsPolicyAndPhoneReturnBadRequest() throws Exception {
        allow(CircleRole.RELATIVE);
        mockMvc.perform(put("/api/v1/circles/{id}/medical-card", circleId)
                        .with(user(relative)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"diagnoses":[],"allergies":[],"omsPolicyNumber":"123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("omsPolicyNumber"));

        mockMvc.perform(post("/api/v1/circles/{id}/contacts", circleId)
                        .with(user(relative)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"kind":"DOCTOR","name":"Иванов","phone":"123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("phone"));
    }

    @Test
    void photoReturnsOkPayloadTooLargeAndUnsupportedMediaType() throws Exception {
        allow(CircleRole.RELATIVE);
        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setPhotoKey(null);
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(circleService.getCircle(eq(circleId), eq(relative))).thenReturn(new ru.mipt.carebridge.dto.CircleResponse());

        MockMultipartFile jpg = new MockMultipartFile(
                "file", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{1, 2, 3});
        mockMvc.perform(multipart("/api/v1/circles/{id}/care-recipient/photo", circleId)
                        .file(jpg).with(request -> { request.setMethod("PUT"); return request; })
                        .with(user(relative)).with(csrf()))
                .andExpect(status().isOk());

        MockMultipartFile large = new MockMultipartFile(
                "file", "photo.jpg", MediaType.IMAGE_JPEG_VALUE,
                new byte[5 * 1024 * 1024 + 1]);
        mockMvc.perform(multipart("/api/v1/circles/{id}/care-recipient/photo", circleId)
                        .file(large).with(request -> { request.setMethod("PUT"); return request; })
                        .with(user(relative)).with(csrf()))
                .andExpect(status().isPayloadTooLarge());

        MockMultipartFile gif = new MockMultipartFile(
                "file", "photo.gif", MediaType.IMAGE_GIF_VALUE, new byte[]{1});
        mockMvc.perform(multipart("/api/v1/circles/{id}/care-recipient/photo", circleId)
                        .file(gif).with(request -> { request.setMethod("PUT"); return request; })
                        .with(user(relative)).with(csrf()))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void repeatedPhotoUploadDoesNotDeleteStableKey() {
        allow(CircleRole.RELATIVE);
        Circle circle = new Circle();
        circle.setId(circleId);
        circle.setPhotoKey("circles/" + circleId + "/care-recipient/photo");
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        org.springframework.mock.web.MockMultipartFile file =
                new MockMultipartFile("file", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{1});
        new CareRecipientProfileService(circleRepository, memberRepository, contactRepository,
                medicalCardRepository, userRepository, new PermissionMatrix(memberRepository), storage)
                .updatePhoto(circleId, relative, file);

        verify(storage, never()).delete(any());
    }

    private void allow(CircleRole role) {
        CircleMember member = new CircleMember();
        member.setCircleId(circleId);
        member.setUserId(currentUser.getId());
        member.setRole(role);
        when(memberRepository.findByCircleIdAndUserId(circleId, currentUser.getId()))
                .thenReturn(Optional.of(member));
    }
}
