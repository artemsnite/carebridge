package ru.mipt.carebridge.intake;

import org.springframework.stereotype.Component;

import java.time.*;
import java.util.ArrayList;
import java.util.List;

/** Generates one occurrence per local date+clock time, resolving DST gaps/overlaps consistently. */
@Component
public class IntakeTimeCalculator {
    public List<Instant> occurrences(MedicationPlan plan, Instant from, Instant to) {
        if (plan.asNeeded() || plan.times().isEmpty()) return List.of();
        LocalDate start = from.atZone(plan.zone()).toLocalDate();
        LocalDate end = to.atZone(plan.zone()).toLocalDate();
        List<Instant> result = new ArrayList<>();
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            if (plan.startDate() != null && day.isBefore(plan.startDate())) continue;
            if (plan.endDate() != null && day.isAfter(plan.endDate())) continue;
            if (!plan.daysOfWeek().isEmpty() && !plan.daysOfWeek().contains(day.getDayOfWeek().getValue())) continue;
            for (LocalTime time : plan.times()) {
                // atZone moves nonexistent spring-forward times into the valid time range,
                // and chooses the earlier offset for a fall-back overlap.
                Instant instant = day.atTime(time).atZone(plan.zone()).toInstant();
                if (!instant.isBefore(from) && instant.isBefore(to)) result.add(instant);
            }
        }
        return result.stream().distinct().sorted().toList();
    }
}
