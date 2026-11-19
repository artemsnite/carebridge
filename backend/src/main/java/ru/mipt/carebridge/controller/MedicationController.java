package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.mipt.carebridge.dto.MedicationRequest;
import ru.mipt.carebridge.dto.MedicationResponse;
import ru.mipt.carebridge.service.MedicationService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/medications")
public class MedicationController {
    private final MedicationService service;

    public MedicationController(MedicationService service) {
        this.service = service;
    }

    @GetMapping
    public List<MedicationResponse> list(@PathVariable UUID circleId, Authentication auth) {
        return service.list(circleId, auth.getName());
    }

    @GetMapping("/{medicationId}")
    public MedicationResponse get(@PathVariable UUID circleId, @PathVariable UUID medicationId, Authentication auth) {
        return service.get(circleId, medicationId, auth.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MedicationResponse create(@PathVariable UUID circleId, @Valid @RequestBody MedicationRequest request,
                                     Authentication auth) {
        return service.create(circleId, auth.getName(), request);
    }

    @PutMapping("/{medicationId}")
    public MedicationResponse update(@PathVariable UUID circleId, @PathVariable UUID medicationId,
                                     @Valid @RequestBody MedicationRequest request, Authentication auth) {
        return service.update(circleId, medicationId, auth.getName(), request);
    }

    @DeleteMapping("/{medicationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID circleId, @PathVariable UUID medicationId, Authentication auth) {
        service.cancel(circleId, medicationId, auth.getName());
    }

    @PutMapping(value = "/{medicationId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MedicationResponse uploadPhoto(@PathVariable UUID circleId, @PathVariable UUID medicationId,
                                          @RequestPart("file") MultipartFile file, Authentication auth) {
        return service.uploadPhoto(circleId, medicationId, auth.getName(), file);
    }

    @DeleteMapping("/{medicationId}/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable UUID circleId, @PathVariable UUID medicationId, Authentication auth) {
        service.deletePhoto(circleId, medicationId, auth.getName());
    }
}
