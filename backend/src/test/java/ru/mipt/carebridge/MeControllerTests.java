package ru.mipt.carebridge;

import java.time.Instant;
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

import ru.mipt.carebridge.controller.MeController;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.AuthService;
import ru.mipt.carebridge.service.GarageStorageService;
import ru.mipt.carebridge.service.ProfileService;
import ru.mipt.carebridge.service.RateLimitService;
import ru.mipt.carebridge.service.TelegramLinkService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MeController.class)
@Import(ProfileService.class)
class MeControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private GarageStorageService storage;

    @MockitoBean
    private RateLimitService rateLimitService;

    @MockitoBean
    private TelegramLinkService telegramLinkService;

    private final String email = "user@example.com";
    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setName("Анна");
        user.setTimeZone("Europe/Moscow");
        user.setEmailVerified(false);
        user.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));

        reset(authService, userRepository, storage);
        when(userRepository.findByEmail(email)).thenReturn(java.util.Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(storage.signedUrl(any(String.class)))
                .thenReturn("http://localhost:3900/carebridge/photo");
    }

    @Test
    void patchReturnsOk() throws Exception {
        mockMvc.perform(patch("/api/v1/me")
                        .with(user(email))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phone": "+79161234567",
                                  "timeZone": "Europe/Moscow"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("+79161234567"))
                .andExpect(jsonPath("$.timeZone").value("Europe/Moscow"));
    }

    @Test
    void patchReturnsBadRequestForInvalidPhone() throws Exception {
        mockMvc.perform(patch("/api/v1/me")
                        .with(user(email))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"phone": "123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("phone"));
    }

    @Test
    void patchReturnsBadRequestForInvalidTimeZone() throws Exception {
        mockMvc.perform(patch("/api/v1/me")
                        .with(user(email))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"timeZone": "Invalid/Zone"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("timeZone"));
    }

    @Test
    void patchReturnsBadRequestForWhitespaceOnlyName() throws Exception {
        mockMvc.perform(patch("/api/v1/me")
                        .with(user(email))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"));
    }

    @Test
    void putMultipartPhotoReturnsOk() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        mockMvc.perform(multipart("/api/v1/me/photo")
                        .file(file)
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").value(
                        "http://localhost:3900/carebridge/photo"
                ));

        verify(storage).put(
                eq("users/" + user.getId() + "/photo"),
                any(byte[].class),
                eq(MediaType.IMAGE_JPEG_VALUE)
        );
    }

    @Test
    void putMultipartPhotoReturnsPayloadTooLarge() throws Exception {
        byte[] content = new byte[5 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                content
        );

        mockMvc.perform(multipart("/api/v1/me/photo")
                        .file(file)
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void putMultipartPhotoReturnsUnsupportedMediaType() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.gif",
                MediaType.IMAGE_GIF_VALUE,
                new byte[]{1, 2, 3}
        );

        mockMvc.perform(multipart("/api/v1/me/photo")
                        .file(file)
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        })
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void deletePhotoReturnsNoContent() throws Exception {
        String photoKey = "users/" + user.getId() + "/photo";
        user.setPhotoKey(photoKey);

        mockMvc.perform(delete("/api/v1/me/photo")
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(storage).delete(photoKey);
    }

}
