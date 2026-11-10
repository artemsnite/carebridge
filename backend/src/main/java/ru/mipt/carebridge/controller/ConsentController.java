package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import ru.mipt.carebridge.dto.ConsentResponse;
import ru.mipt.carebridge.dto.RecordConsentRequest;
import ru.mipt.carebridge.service.ConsentService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/consent")
public class ConsentController {

    private final ConsentService consentService;

    public ConsentController(ConsentService consentService) {
        this.consentService = consentService;
    }

    @GetMapping
    public ResponseEntity<ConsentResponse> getConsent(
            @PathVariable UUID circleId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                consentService.getConsent(circleId, authentication.getName())
        );
    }

    @PutMapping
    public ResponseEntity<ConsentResponse> recordConsent(
            @PathVariable UUID circleId,
            @Valid @RequestBody RecordConsentRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                consentService.recordConsent(
                        circleId,
                        request,
                        authentication.getName()
                )
        );
    }

    @DeleteMapping
    public ResponseEntity<Void> revokeConsent(
            @PathVariable UUID circleId,
            Authentication authentication
    ) {
        consentService.revokeConsent(circleId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}