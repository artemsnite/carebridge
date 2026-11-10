package ru.mipt.carebridge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ru.mipt.carebridge.controller.InvitationController;
import ru.mipt.carebridge.exception.AlreadyInvitedException;
import ru.mipt.carebridge.exception.InvitationNotFoundException;
import ru.mipt.carebridge.exception.InvitationNotPendingException;
import ru.mipt.carebridge.service.InvitationService;
import ru.mipt.carebridge.service.RateLimitService;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InvitationController.class)
class InvitationControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InvitationService invitationService;

    @MockitoBean
    private RateLimitService rateLimitService;

    private final UUID circleId = UUID.randomUUID();
    private final String email = "user@example.com";

    @Test
    void unknownInvitationTokenReturnsNotFound() throws Exception {
        String token = "unknown-token";

        when(invitationService.getInvitationPreview(token))
                .thenThrow(new InvitationNotFoundException());

        mockMvc.perform(get("/api/v1/invitations/{token}", token).with(user(email)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.type")
                        .value("https://carebridge.ru/problems/not-found"));

        verify(invitationService).getInvitationPreview(token);
    }

    @Test
    void duplicateInvitationReturnsConflict() throws Exception {
        when(invitationService.createInvitation(
                eq(circleId),
                any(),
                eq(email)
        )).thenThrow(new AlreadyInvitedException());

        mockMvc.perform(post(
                        "/api/v1/circles/{circleId}/invitations",
                        circleId)
                        .with(user(email))
                        .with(csrf())
                        .contentType("application/json")
                        .content("""
                                {
                                    "email": "invited@example.com",
                                    "role": "CAREGIVER"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.type")
                        .value("https://carebridge.ru/problems/already-invited"));

        verify(invitationService).createInvitation(
                eq(circleId),
                any(),
                eq(email)
        );
    }

    @Test
    void revokeInvitationNotPendingReturnsConflict() throws Exception {
        UUID invitationId = UUID.randomUUID();

        doThrow(new InvitationNotPendingException())
                .when(invitationService)
                .revokeInvitation(circleId, invitationId, email);

        mockMvc.perform(delete(
                        "/api/v1/circles/{circleId}/invitations/{invitationId}",
                        circleId,
                        invitationId)
                        .with(user(email))
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.type")
                        .value("https://carebridge.ru/problems/invitation-not-pending"));

        verify(invitationService)
                .revokeInvitation(circleId, invitationId, email);
    }
}
