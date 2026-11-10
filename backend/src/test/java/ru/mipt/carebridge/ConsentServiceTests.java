package ru.mipt.carebridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;

import ru.mipt.carebridge.dto.ConsentGrantedBy;
import ru.mipt.carebridge.dto.ConsentMethod;
import ru.mipt.carebridge.dto.ConsentResponse;
import ru.mipt.carebridge.dto.RecordConsentRequest;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.Consent;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.ConsentNotFoundException;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.ConsentRepository;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.ConsentService;
import ru.mipt.carebridge.service.PermissionMatrix;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConsentServiceTests {

    private static final String EMAIL = "owner@mail.com";

    @Mock
    private ConsentRepository consentRepository;

    @Mock
    private CircleRepository circleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PermissionMatrix permissionMatrix;

    private ConsentService consentService;

    private UUID circleId;
    private User owner;
    private Circle circle;

    @BeforeEach
    void setUp() {
        consentService = new ConsentService(
                consentRepository,
                circleRepository,
                userRepository,
                permissionMatrix
        );

        circleId = UUID.randomUUID();

        owner = new User();
        owner.setId(UUID.randomUUID());
        owner.setEmail(EMAIL);
        owner.setName("Test Owner");

        circle = new Circle();
        circle.setId(circleId);
        circle.setName("Test Circle");

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(owner));
    }

    @Test
    void getConsentShouldReturnActiveConsent() {
        Consent consent = createConsent();

        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.of(consent));

        ConsentResponse response =
                consentService.getConsent(circleId, EMAIL);

        assertNotNull(response);
        assertEquals(circleId, response.getCircleId());
        assertEquals(ConsentGrantedBy.CARE_RECIPIENT,
                response.getGrantedBy());
        assertEquals(ConsentMethod.SIGNED_PAPER,
                response.getMethod());
        assertEquals(owner.getId(),
                response.getRecordedBy().getId());

        verify(permissionMatrix).require(
                circleId,
                owner.getId(),
                PermissionMatrix.Section.CONSENT,
                PermissionMatrix.Action.READ
        );
    }

    @Test
    void getConsentShouldThrowWhenConsentDoesNotExist() {
        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.empty());

        assertThrows(
                ConsentNotFoundException.class,
                () -> consentService.getConsent(circleId, EMAIL)
        );
    }

    @Test
    void recordConsentShouldCreateNewConsent() {
        RecordConsentRequest request = createRequest();

        when(circleRepository.findById(circleId))
                .thenReturn(Optional.of(circle));

        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.empty());

        when(consentRepository.save(any(Consent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ConsentResponse response =
                consentService.recordConsent(circleId, request, EMAIL);

        assertNotNull(response);
        assertEquals(circleId, response.getCircleId());
        assertEquals(ConsentGrantedBy.CARE_RECIPIENT,
                response.getGrantedBy());
        assertEquals(ConsentMethod.SIGNED_PAPER,
                response.getMethod());
        assertEquals(owner.getId(),
                response.getRecordedBy().getId());
        assertNotNull(response.getRecordedAt());

        verify(consentRepository).save(any(Consent.class));
    }

    @Test
    void recordConsentShouldUpdateExistingConsent() {
        Consent existingConsent = createConsent();
        RecordConsentRequest request = createRequest();
        request.setMethod(ConsentMethod.IN_APP);

        when(circleRepository.findById(circleId))
                .thenReturn(Optional.of(circle));

        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.of(existingConsent));

        when(consentRepository.save(any(Consent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ConsentResponse response =
                consentService.recordConsent(circleId, request, EMAIL);

        assertEquals(ConsentMethod.IN_APP, response.getMethod());

        verify(consentRepository).save(existingConsent);
    }

    @Test
    void revokeConsentShouldSetRevokedAt() {
        Consent consent = createConsent();

        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.of(consent));

        consentService.revokeConsent(circleId, EMAIL);

        assertNotNull(consent.getRevokedAt());

        verify(consentRepository).save(consent);
    }

    @Test
    void revokeConsentShouldThrowWhenActiveConsentDoesNotExist() {
        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.empty());

        assertThrows(
                ConsentNotFoundException.class,
                () -> consentService.revokeConsent(circleId, EMAIL)
        );
    }

    @Test
    void recordConsentAfterRevocationShouldCreateNewRecord() {
        Consent oldConsent = createConsent();
        oldConsent.setRevokedAt(Instant.parse("2026-01-02T10:00:00Z"));

        RecordConsentRequest request = createRequest();

        when(circleRepository.findById(circleId))
                .thenReturn(Optional.of(circle));

        when(consentRepository
                .findTopByCircle_IdAndRevokedAtIsNullOrderByRecordedAtDesc(circleId))
                .thenReturn(Optional.empty());

        when(consentRepository.save(any(Consent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        consentService.recordConsent(circleId, request, EMAIL);

        ArgumentCaptor<Consent> captor =
                ArgumentCaptor.forClass(Consent.class);

        verify(consentRepository).save(captor.capture());

        Consent newConsent = captor.getValue();

        assertNotEquals(oldConsent.getId(), newConsent.getId());
        assertNotNull(oldConsent.getRevokedAt());
        assertNull(newConsent.getRevokedAt());
    }

    private Consent createConsent() {
        Consent consent = new Consent();

        consent.setId(UUID.randomUUID());
        consent.setCircle(circle);
        consent.setGrantedBy(ConsentGrantedBy.CARE_RECIPIENT);
        consent.setMethod(ConsentMethod.SIGNED_PAPER);
        consent.setGrantedAt(Instant.parse("2026-01-01T10:00:00Z"));
        consent.setRecordedBy(owner);
        consent.setRecordedAt(Instant.parse("2026-01-01T11:00:00Z"));

        return consent;
    }

    private RecordConsentRequest createRequest() {
        RecordConsentRequest request = new RecordConsentRequest();

        request.setGrantedBy(ConsentGrantedBy.CARE_RECIPIENT);
        request.setMethod(ConsentMethod.SIGNED_PAPER);
        request.setGrantedAt(Instant.parse("2026-01-01T10:00:00Z"));
        request.setNote("Test consent");

        return request;
    }
}
