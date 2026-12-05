package ru.mipt.carebridge.duty;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Дежурства за период, развёрнутые по дням (CAL-03) */
@RestController
@RequestMapping("/api/v1/circles/{circleId}/duty-shifts")
public class DutyShiftController {
    private final DutyService service;

    public DutyShiftController(DutyService service) {
        this.service = service;
    }

    @GetMapping
    public List<DutyShiftResponse> list(@PathVariable UUID circleId,
                                        @RequestParam LocalDate from,
                                        @RequestParam LocalDate to,
                                        Authentication authentication) {
        return service.shifts(circleId, authentication.getName(), from, to);
    }
}
