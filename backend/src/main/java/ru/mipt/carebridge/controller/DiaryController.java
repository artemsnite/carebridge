package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.mipt.carebridge.dto.DiaryEntryRequest;
import ru.mipt.carebridge.dto.DiaryEntryResponse;
import ru.mipt.carebridge.dto.WellbeingRequest;
import ru.mipt.carebridge.service.DiaryService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/diary")
public class DiaryController {
    private final DiaryService service;

    public DiaryController(DiaryService service) {
        this.service = service;
    }

    @GetMapping
    public List<DiaryEntryResponse> list(@PathVariable UUID circleId, Authentication auth) {
        return service.list(circleId, auth.getName());
    }

    @GetMapping("/{entryId}")
    public DiaryEntryResponse get(@PathVariable UUID circleId, @PathVariable UUID entryId, Authentication auth) {
        return service.get(circleId, entryId, auth.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DiaryEntryResponse create(@PathVariable UUID circleId, @Valid @RequestBody DiaryEntryRequest request,
                                     Authentication auth) {
        return service.create(circleId, auth.getName(), request);
    }

    @PutMapping("/{entryId}")
    public DiaryEntryResponse update(@PathVariable UUID circleId, @PathVariable UUID entryId,
                                     @Valid @RequestBody DiaryEntryRequest request, Authentication auth) {
        return service.update(circleId, entryId, auth.getName(), request);
    }

    @PostMapping("/wellbeing")
    @ResponseStatus(HttpStatus.CREATED)
    public DiaryEntryResponse recordWellbeing(@PathVariable UUID circleId, @Valid @RequestBody WellbeingRequest request,
                                              Authentication auth) {
        return service.recordWellbeing(circleId, auth.getName(), request);
    }
}
