package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.mipt.carebridge.dto.CreateSosAlertRequest;
import ru.mipt.carebridge.dto.SosAlertResponse;
import ru.mipt.carebridge.entity.SosStatus;
import ru.mipt.carebridge.service.SosAlertService;
import ru.mipt.carebridge.dto.ResolveSosAlertRequest;
import ru.mipt.carebridge.dto.SosResponseRequest;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/sos")
public class SosAlertController {

    private final SosAlertService sosAlertService;

    public SosAlertController(SosAlertService sosAlertService) {
        this.sosAlertService = sosAlertService;
    }

    @PostMapping
    public ResponseEntity<SosAlertResponse> create(
            @PathVariable UUID circleId,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody(required = false) CreateSosAlertRequest request,
            Authentication authentication
    ) {
        SosAlertResponse response = sosAlertService.create(
                circleId, idempotencyKey, request, authentication.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<SosAlertResponse>> list(
            @PathVariable UUID circleId,
            @RequestParam(required = false) SosStatus status,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                sosAlertService.list(circleId, status, authentication.getName())
        );
    }

    @PostMapping("/{alertId}/cancel")
    public ResponseEntity<SosAlertResponse> cancel(
            @PathVariable UUID circleId,
            @PathVariable UUID alertId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                sosAlertService.cancel(circleId, alertId, authentication.getName())
        );
    }

    @PostMapping("/{alertId}/resolve")
    public ResponseEntity<SosAlertResponse> resolve(
            @PathVariable UUID circleId,
            @PathVariable UUID alertId,
            @Valid @RequestBody(required = false) ResolveSosAlertRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                sosAlertService.resolve(
                        circleId,
                        alertId,
                        request == null ? null : request.getComment(),
                        authentication.getName()
                )
        );
    }

    @PostMapping("/{alertId}/responses")
    public ResponseEntity<SosAlertResponse> respond(
            @PathVariable UUID circleId,
            @PathVariable UUID alertId,
            @Valid @RequestBody SosResponseRequest request,
            Authentication authentication
    ) {
        SosAlertResponse response = sosAlertService.respond(
                circleId,
                alertId,
                request.getKind(),
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
}