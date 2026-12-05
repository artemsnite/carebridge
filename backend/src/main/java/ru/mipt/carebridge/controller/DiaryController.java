package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.mipt.carebridge.dto.DiaryEntryRequest;
import ru.mipt.carebridge.dto.DiaryEntryResponse;
import ru.mipt.carebridge.dto.DiaryPage;
import ru.mipt.carebridge.dto.WellbeingRequest;
import ru.mipt.carebridge.service.DiaryService;

import java.time.DateTimeException;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/diary")
public class DiaryController {
    private final DiaryService service;

    public DiaryController(DiaryService service) {
        this.service = service;
    }

    @GetMapping
    public DiaryPage list(@PathVariable UUID circleId,
                          @RequestParam(required = false) String cursor,
                          @RequestParam(defaultValue = "30") int limit,
                          Authentication auth) {
        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit должен быть от 1 до 100");
        }
        DiaryService.Cursor position;
        try {
            position = cursor == null ? null : DiaryService.Cursor.decode(cursor);
        } catch (IllegalArgumentException | DateTimeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректный курсор", exception);
        }
        return service.list(circleId, auth.getName(), position, limit);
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

    @DeleteMapping("/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID circleId, @PathVariable UUID entryId, Authentication auth) {
        service.delete(circleId, entryId, auth.getName());
    }

    @PostMapping("/wellbeing")
    @ResponseStatus(HttpStatus.CREATED)
    public DiaryEntryResponse recordWellbeing(@PathVariable UUID circleId, @Valid @RequestBody WellbeingRequest request,
                                              Authentication auth) {
        return service.recordWellbeing(circleId, auth.getName(), request);
    }
}
