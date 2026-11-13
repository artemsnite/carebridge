package ru.mipt.carebridge;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ru.mipt.carebridge.controller.CircleController;
import ru.mipt.carebridge.controller.ConsentController;
import ru.mipt.carebridge.dto.CircleResponse;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.ConsentRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.CircleService;
import ru.mipt.carebridge.service.ConsentService;
import ru.mipt.carebridge.service.PermissionMatrix;
import ru.mipt.carebridge.service.RateLimitService;

@WebMvcTest({ConsentController.class, CircleController.class})
@Import({ConsentService.class, PermissionMatrix.class})
class ConsentControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConsentRepository consentRepository;

    @MockitoBean
    private CircleRepository circleRepository;

    @MockitoBean
    private CircleMemberRepository memberRepository;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private CircleService circleService;

    @MockitoBean
    private RateLimitService rateLimitService;

    private final UUID circleId = UUID.randomUUID();

    private final String ownerEmail = "owner@example.com";
    private final String relativeEmail = "relative@example.com";

    private User owner;
    private User relative;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setEmail(ownerEmail);
        owner.setName("Owner");

        relative = new User();
        relative.setId(UUID.randomUUID());
        relative.setEmail(relativeEmail);
        relative.setName("Relative");

        when(userRepository.findByEmail(ownerEmail))
                .thenReturn(Optional.of(owner));

        when(userRepository.findByEmail(relativeEmail))
                .thenReturn(Optional.of(relative));

        when(consentRepository.save(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void getWithoutConsentReturns404WithConsentMissingType() throws Exception {
        allow(owner, CircleRole.OWNER);

        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.empty());

        mockMvc.perform(get(
                        "/api/v1/circles/{circleId}/consent",
                        circleId
                ).with(user(ownerEmail)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type")
                        .value(org.hamcrest.Matchers.containsString(
                                "/consent-missing"
                        )));
    }

    @Test
    void relativeCannotRecordConsent() throws Exception {
        allow(relative, CircleRole.RELATIVE);

        mockMvc.perform(put(
                        "/api/v1/circles/{circleId}/consent",
                        circleId
                )
                        .with(user(relativeEmail))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grantedBy": "CARE_RECIPIENT",
                                  "method": "SIGNED_PAPER",
                                  "grantedAt": "%s",
                                  "note": "Consent"
                                }
                                """.formatted(Instant.now())))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanRecordConsentAndCircleShowsConsentRecorded() throws Exception {
        allow(owner, CircleRole.OWNER);

        Circle circle = new Circle();
        circle.setId(circleId);

        when(circleRepository.findById(circleId))
                .thenReturn(Optional.of(circle));

        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.empty());

        mockMvc.perform(put(
                        "/api/v1/circles/{circleId}/consent",
                        circleId
                )
                        .with(user(ownerEmail))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "grantedBy": "CARE_RECIPIENT",
                                  "method": "SIGNED_PAPER",
                                  "grantedAt": "%s",
                                  "note": "Consent recorded"
                                }
                                """.formatted(Instant.now())))
                .andExpect(status().isOk());

        CircleResponse response = new CircleResponse();
        response.setConsentRecorded(true);

        when(circleService.getCircle(circleId, ownerEmail))
                .thenReturn(response);

        mockMvc.perform(get(
                        "/api/v1/circles/{circleId}",
                        circleId
                ).with(user(ownerEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consentRecorded").value(true));
    }

    private void allow(User user, CircleRole role) {
        CircleMember member = new CircleMember();
        member.setCircleId(circleId);
        member.setUserId(user.getId());
        member.setRole(role);

        when(memberRepository.findByCircleIdAndUserId(
                circleId,
                user.getId()
        )).thenReturn(Optional.of(member));
    }
}