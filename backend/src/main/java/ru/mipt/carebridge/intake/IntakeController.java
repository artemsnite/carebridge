package ru.mipt.carebridge.intake;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Routes conform to docs/openapi.json 0.4.0. */
@RestController
@RequestMapping("/api/v1/circles/{circleId}/intakes")
public class IntakeController {
    private final IntakeService service;

    public IntakeController(IntakeService service) {
        this.service = service;
    }

    @GetMapping
    public List<IntakeResponse> list(
            @PathVariable UUID circleId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Authentication authentication) {
        return service.list(circleId, date, authentication.getName());
    }

    @PostMapping("/{intakeId}/mark")
    public IntakeResponse mark(@PathVariable UUID circleId, @PathVariable UUID intakeId,
                               @Valid @RequestBody MarkIntakeRequest request,
                               Authentication authentication) {
        return service.mark(circleId, intakeId, request, authentication.getName());
    }

    @PostMapping
    public ResponseEntity<IntakeResponse> asNeeded(@PathVariable UUID circleId,
                                                   @RequestHeader("Idempotency-Key") UUID key,
                                                   @Valid @RequestBody AsNeededIntakeRequest request,
                                                   Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.recordAsNeeded(circleId, request, key, authentication.getName()));
    }
}
