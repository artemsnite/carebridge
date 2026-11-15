package ru.mipt.carebridge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ru.mipt.carebridge.controller.SosAlertController;
import ru.mipt.carebridge.service.RateLimitService;
import ru.mipt.carebridge.service.SosAlertService;
import ru.mipt.carebridge.dto.SosAlertResponse;
import ru.mipt.carebridge.entity.SosResponseKind;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SosAlertController.class)
class SosAlertControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SosAlertService sosAlertService;

    @MockitoBean
    private RateLimitService rateLimitService;

    private final UUID circleId = UUID.randomUUID();
    private final UUID alertId = UUID.randomUUID();
    private final String email = "user@example.com";

    @Test
    void listReturnsOkAndEmptyArray() throws Exception {
        when(sosAlertService.list(circleId, null, email))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/v1/circles/{circleId}/sos", circleId)
                        .with(user(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());

        verify(sosAlertService).list(circleId, null, email);
    }

    @Test
    void createReturnsCreated() throws Exception {
        UUID idempotencyKey = UUID.randomUUID();

        when(sosAlertService.create(
                eq(circleId),
                eq(idempotencyKey),
                any(),
                eq(email)
        )).thenReturn(null);

        mockMvc.perform(post("/api/v1/circles/{circleId}/sos", circleId)
                        .with(user(email))
                        .with(csrf())
                        .header("Idempotency-Key", idempotencyKey.toString())
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isCreated());

        verify(sosAlertService).create(
                eq(circleId),
                eq(idempotencyKey),
                any(),
                eq(email)
        );
    }

    @Test
    void cancelReturnsOk() throws Exception {
        when(sosAlertService.cancel(circleId, alertId, email))
                .thenReturn(null);

        mockMvc.perform(post(
                        "/api/v1/circles/{circleId}/sos/{alertId}/cancel",
                        circleId, alertId)
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isOk());

        verify(sosAlertService).cancel(circleId, alertId, email);
    }

    @Test
    void resolveReturnsOk() throws Exception {
        String comment = "Помощь больше не нужна";

        when(sosAlertService.resolve(circleId, alertId, comment, email))
                .thenReturn(null);

        mockMvc.perform(post(
                        "/api/v1/circles/{circleId}/sos/{alertId}/resolve",
                        circleId, alertId)
                        .with(user(email))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"comment\":\"" + comment + "\"}"))
                .andExpect(status().isOk());

        verify(sosAlertService).resolve(circleId, alertId, comment, email);
    }

    @Test
    void createWithoutIdempotencyKeyReturnsBadRequestProblem() throws Exception {
        mockMvc.perform(post("/api/v1/circles/{circleId}/sos", circleId)
                        .with(user(email))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/problem+json"));
    }

    @Test
    void createWithInvalidIdempotencyKeyReturnsBadRequestProblem() throws Exception {
        mockMvc.perform(post("/api/v1/circles/{circleId}/sos", circleId)
                        .with(user(email))
                        .with(csrf())
                        .header("Idempotency-Key", "not-a-uuid")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/problem+json"));
    }

    @Test
    void listWithInvalidCircleIdReturnsBadRequestProblem() throws Exception {
        mockMvc.perform(get("/api/v1/circles/{circleId}/sos", "not-a-uuid")
                        .with(user(email)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/problem+json"));
    }

    @Test
    void unsupportedMethodReturnsMethodNotAllowedProblem() throws Exception {
        mockMvc.perform(get(
                        "/api/v1/circles/{circleId}/sos/{alertId}/cancel",
                        circleId, alertId)
                        .with(user(email)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/problem+json"));
    }

    @Test
    void respondReturnsOk() throws Exception {
        when(sosAlertService.respond(
                circleId,
                alertId,
                SosResponseKind.GOING,
                email
        )).thenReturn(null);

        mockMvc.perform(post(
                        "/api/v1/circles/{circleId}/sos/{alertId}/responses",
                        circleId, alertId)
                        .with(user(email))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"kind\":\"GOING\"}"))
                .andExpect(status().isOk());

        verify(sosAlertService).respond(
                circleId,
                alertId,
                SosResponseKind.GOING,
                email
        );
    }

    @Test
    void respondWithInvalidKindReturnsBadRequest() throws Exception {
        mockMvc.perform(post(
                        "/api/v1/circles/{circleId}/sos/{alertId}/responses",
                        circleId, alertId)
                        .with(user(email))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"kind\":\"UNABLE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void respondWithoutKindReturnsBadRequest() throws Exception {
        mockMvc.perform(post(
                        "/api/v1/circles/{circleId}/sos/{alertId}/responses",
                        circleId, alertId)
                        .with(user(email))
                        .with(csrf())
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}