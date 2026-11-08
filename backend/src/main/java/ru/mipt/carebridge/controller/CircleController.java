package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import ru.mipt.carebridge.dto.CircleResponse;
import ru.mipt.carebridge.dto.CreateCircleRequest;
import ru.mipt.carebridge.service.CircleService;
import ru.mipt.carebridge.dto.UpdateCircleRequest;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles")
public class CircleController {

    private final CircleService circleService;

    public CircleController(CircleService circleService) {
        this.circleService = circleService;
    }

    @PostMapping
    public ResponseEntity<CircleResponse> createCircle(
            @Valid @RequestBody CreateCircleRequest request,
            Authentication authentication
    ) {
        CircleResponse response = circleService.createCircle(
                request,
                authentication.getName()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping
    public ResponseEntity<List<CircleResponse>> listCircles(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                circleService.listCircles(authentication.getName())
        );
    }

    @GetMapping("/{circleId}")
    public ResponseEntity<CircleResponse> getCircle(
            @PathVariable UUID circleId,
            Authentication authentication
    ) {
        CircleResponse response = circleService.getCircle(
                circleId,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{circleId}")
    public ResponseEntity<CircleResponse> updateCircle(
            @PathVariable UUID circleId,
            @Valid @RequestBody UpdateCircleRequest request,
            Authentication authentication
    ) {
        CircleResponse response = circleService.updateCircle(
                circleId,
                request,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
}