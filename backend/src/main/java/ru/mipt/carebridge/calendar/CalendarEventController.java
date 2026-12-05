package ru.mipt.carebridge.calendar;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** События календаря по контракту 0.5.0 (CAL-01, CAL-02) */
@RestController
@RequestMapping("/api/v1/circles/{circleId}/events")
public class CalendarEventController {
    private final CalendarEventService service;
    private final CalendarEventMapper mapper;

    public CalendarEventController(CalendarEventService service, CalendarEventMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    /** События за дни from…to включительно в поясе подопечного, повторения развёрнуты */
    @GetMapping
    public List<EventOccurrenceResponse> list(
            @PathVariable UUID circleId,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to,
            Authentication auth
    ) {
        ZoneId zone = service.zone(circleId);
        Instant[] period = CalendarTimes.period(from, to, zone);
        return mapper.toOccurrences(service.list(circleId, auth.getName(), period[0], period[1]), zone);
    }

    @GetMapping("/{eventId}")
    public EventResponse get(@PathVariable UUID circleId, @PathVariable UUID eventId, Authentication auth) {
        return mapper.toResponse(service.get(circleId, eventId, auth.getName()), service.zone(circleId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse create(
            @PathVariable UUID circleId,
            @Valid @RequestBody EventRequest request,
            Authentication auth
    ) {
        ZoneId zone = service.zone(circleId);
        return mapper.toResponse(service.create(circleId, auth.getName(), mapper.toInternal(request, zone)), zone);
    }

    @PutMapping("/{eventId}")
    public EventResponse update(
            @PathVariable UUID circleId,
            @PathVariable UUID eventId,
            @Valid @RequestBody EventRequest request,
            Authentication auth
    ) {
        ZoneId zone = service.zone(circleId);
        return mapper.toResponse(
                service.update(circleId, eventId, auth.getName(), mapper.toInternal(request, zone)), zone);
    }

    @DeleteMapping("/{eventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID circleId, @PathVariable UUID eventId, Authentication auth) {
        service.delete(circleId, eventId, auth.getName());
    }
}
