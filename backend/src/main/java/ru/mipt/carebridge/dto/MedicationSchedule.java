package ru.mipt.carebridge.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

public record MedicationSchedule(
        @NotNull Boolean asNeeded,
        @Size(max = 12) List<@NotNull @Pattern(regexp = "([01][0-9]|2[0-3]):[0-5][0-9]") String> times,
        @Size(max = 7) List<@NotNull @Min(1) @Max(7) Integer> daysOfWeek,
        @NotNull LocalDate startDate,
        LocalDate endDate
) {
    public MedicationSchedule {
        times = times == null ? List.of() : times;
        daysOfWeek = daysOfWeek == null ? List.of() : daysOfWeek;
    }

    @JsonIgnore
    @AssertTrue(message = "Укажите время приёма или уберите время и дни для приёма по необходимости")
    public boolean isTimingValid() {
        if (asNeeded == null) {
            return true;
        }
        if (asNeeded) {
            return times.isEmpty() && daysOfWeek.isEmpty();
        }
        return !times.isEmpty() && new HashSet<>(times).size() == times.size()
                && new HashSet<>(daysOfWeek).size() == daysOfWeek.size();
    }

    @JsonIgnore
    @AssertTrue(message = "Конец курса должен быть не раньше его начала")
    public boolean isDateRangeValid() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }
}
