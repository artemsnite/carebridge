package ru.mipt.carebridge.intake;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;

/**
 * MED-01–03 adapter. Source migration V11__medications is maintained in another
 * branch; prefer a JSON projection to avoid coupling to its optional columns.
 * Required columns: medications.id/circle_id and medication_schedules.medication_id.
 * Schedules can store one time per row or an array of times per row.
 * Confirm JSON field names against the merged V11 before approving a PR.
 */
@Repository
public class JdbcMedicationPlanSource implements MedicationPlanSource {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public JdbcMedicationPlanSource(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public List<MedicationPlan> activeSchedules() {
        return jdbc.query("""
                SELECT m.id AS medication_id, m.circle_id, c.time_zone,
                       to_jsonb(m) AS medication, to_jsonb(ms) AS schedule
                FROM medication_schedules ms
                JOIN medications m ON m.id = ms.medication_id
                JOIN circles c ON c.id = m.circle_id
                WHERE to_jsonb(m)->>'deleted_at' IS NULL
                  AND coalesce(to_jsonb(m)->>'active', 'true') <> 'false'
                  AND to_jsonb(ms)->>'deleted_at' IS NULL
                  AND coalesce(to_jsonb(ms)->>'active', 'true') <> 'false'
                """, (rs, i) -> {
            try {
                JsonNode med = json.readTree(rs.getString("medication"));
                JsonNode sched = json.readTree(rs.getString("schedule"));
                JsonNode needed = first(sched, "as_needed", "asNeeded", "is_as_needed");
                boolean asNeeded = needed != null && needed.asBoolean(false);
                List<LocalTime> times = new ArrayList<>();
                JsonNode timesNode = first(sched, "times", "local_times", "times_of_day");
                if (timesNode != null && timesNode.isArray()) {
                    for (JsonNode value : timesNode) times.add(LocalTime.parse(value.asText()));
                } else if (timesNode != null && timesNode.isTextual()) {
                    times.add(LocalTime.parse(timesNode.asText()));
                } else {
                    JsonNode single = first(sched, "local_time", "time_local", "time", "time_of_day");
                    if (single != null && !single.isNull()) times.add(LocalTime.parse(single.asText()));
                }
                if (!asNeeded && times.isEmpty()) {
                    throw new IllegalArgumentException("Scheduled medication missing time(s)");
                }
                Set<Integer> days = new HashSet<>();
                JsonNode weekday = first(sched, "days_of_week", "daysOfWeek", "weekdays");
                if (weekday != null && weekday.isArray()) {
                    weekday.forEach(node -> days.add(node.asInt()));
                }
                LocalDate start = parseDate(first(sched, "start_date", "startDate"));
                LocalDate end = parseDate(first(sched, "end_date", "endDate"));
                if (start == null) start = parseDate(first(med, "start_date", "startDate"));
                if (end == null) end = parseDate(first(med, "end_date", "endDate"));
                return new MedicationPlan(
                        rs.getObject("medication_id", UUID.class),
                        rs.getObject("circle_id", UUID.class),
                        ZoneId.of(rs.getString("time_zone")),
                        asNeeded, List.copyOf(times), Set.copyOf(days), start, end
                );
            } catch (Exception ex) {
                throw new IllegalStateException("Unsupported MED-01–03 schedule schema; update JdbcMedicationPlanSource", ex);
            }
        });
    }

    private static JsonNode first(JsonNode root, String... keys) {
        for (String key : keys) {
            JsonNode node = root.get(key);
            if (node != null && !node.isNull()) return node;
        }
        return null;
    }

    private static LocalDate parseDate(JsonNode node) {
        return node == null || node.isNull() ? null : LocalDate.parse(node.asText());
    }
}
