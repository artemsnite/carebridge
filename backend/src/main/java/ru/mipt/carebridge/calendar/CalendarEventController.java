package ru.mipt.carebridge.calendar;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/events")
public class CalendarEventController {
    private final CalendarEventService service;

    public CalendarEventController(CalendarEventService service) {
        this.service = service;
    }

    @GetMapping
    public List<CalendarOccurrence> list(
            @PathVariable UUID circleId,
            @RequestParam Instant from,
            @RequestParam Instant to,
            Authentication auth
    ) {
        return service.list(circleId, auth.getName(), from, to);
    }

    @GetMapping("/{eventId}")
    public CalendarEventResponse get(
            @PathVariable UUID circleId,
            @PathVariable UUID eventId,
            Authentication auth
    ) {
        return service.get(circleId, eventId, auth.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CalendarEventResponse create(
            @PathVariable UUID circleId,
            @Valid @RequestBody CalendarEventRequest request,
            Authentication auth
    ) {
        return service.create(circleId, auth.getName(), request);
    }

    @PutMapping("/{eventId}")
    public CalendarEventResponse update(
            @PathVariable UUID circleId,
            @PathVariable UUID eventId,
            @Valid @RequestBody CalendarEventRequest request,
            Authentication auth
    ) {
        return service.update(circleId, eventId, auth.getName(), request);
    }

    @DeleteMapping("/{eventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID circleId,
            @PathVariable UUID eventId,
            Authentication auth
    ) {
        service.delete(circleId, eventId, auth.getName());
    }
}
