package ru.mipt.carebridge.duty;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/duties")
public class DutyController {
    private final DutyService service;

    public DutyController(DutyService service) {
        this.service = service;
    }

    @GetMapping
    public List<DutyResponse> list(@PathVariable UUID circleId, Authentication authentication) {
        return service.list(circleId, authentication.getName());
    }

    @GetMapping("/current")
    public List<CurrentDutyResponse> current(@PathVariable UUID circleId,
                                              @RequestParam(required = false) Instant at,
                                              Authentication authentication) {
        return service.current(circleId, authentication.getName(), at);
    }

    @GetMapping("/{dutyId}")
    public DutyResponse get(@PathVariable UUID circleId, @PathVariable UUID dutyId,
                            Authentication authentication) {
        return service.get(circleId, dutyId, authentication.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DutyResponse create(@PathVariable UUID circleId, @Valid @RequestBody DutyRequest request,
                               Authentication authentication) {
        return service.create(circleId, authentication.getName(), request);
    }

    @PutMapping("/{dutyId}")
    public DutyResponse update(@PathVariable UUID circleId, @PathVariable UUID dutyId,
                               @Valid @RequestBody DutyRequest request, Authentication authentication) {
        return service.update(circleId, dutyId, authentication.getName(), request);
    }

    @DeleteMapping("/{dutyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID circleId, @PathVariable UUID dutyId,
                       Authentication authentication) {
        service.delete(circleId, dutyId, authentication.getName());
    }
}
