package ru.mipt.carebridge.duty;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.repository.CircleRepository;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DutyResolver {
    private final DutyRepository duties;
    private final CircleRepository circles;

    public DutyResolver(DutyRepository duties, CircleRepository circles) {
        this.duties = duties;
        this.circles = circles;
    }

    public List<ActiveDuty> active(UUID circleId, Instant at) {
        String zone = circles.findById(circleId).orElseThrow().getTimeZone();
        var local = at.atZone(ZoneId.of(zone));
        return duties.candidates(circleId, local.toLocalDate()).stream()
                .filter(d -> !local.toLocalTime().isBefore(d.getStartTime()))
                .filter(d -> local.toLocalTime().isBefore(d.getEndTime()))
                .filter(d -> hasDay(d.getDaysOfWeek(), local.getDayOfWeek()))
                .map(d -> new ActiveDuty(d.getId(), d.getUserId(), d.getUser().getName(),
                        d.getEndTime().atDate(local.toLocalDate()).atZone(ZoneId.of(zone)).toInstant()))
                .toList();
    }

    private boolean hasDay(String stored, DayOfWeek day) {
        return Arrays.stream(stored.split(","))
                .filter(s -> !s.isBlank())
                .anyMatch(s -> s.equals(Integer.toString(day.getValue())));
    }

    public record ActiveDuty(UUID id, UUID userId, String userName, Instant until) { }
}
