package ru.mipt.carebridge.intake;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.UserRepository;
import ru.mipt.carebridge.service.PermissionMatrix;

import java.sql.Timestamp;
import java.time.*;
import java.util.List;
import java.util.UUID;

/** MED-05: auditable marking; MED-04: read endpoint; PRN entries are never scheduled. */
@Service
public class IntakeService {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final PermissionMatrix permissions;

    public IntakeService(JdbcTemplate jdbc, UserRepository users, PermissionMatrix permissions) {
        this.jdbc = jdbc;
        this.users = users;
        this.permissions = permissions;
    }

    @Transactional(readOnly = true)
    public List<IntakeResponse> list(UUID circleId, LocalDate requestedDate, String actorEmail) {
        authorize(circleId, actorEmail);
        ZoneId zone = zone(circleId);
        LocalDate date = requestedDate == null ? LocalDate.now(zone) : requestedDate;
        Instant from = date.atStartOfDay(zone).toInstant();
        Instant until = date.plusDays(1).atStartOfDay(zone).toInstant();
        return jdbc.query("""
                SELECT i.*, m.name AS medication_name, m.dosage AS dosage,
                       to_jsonb(m)->>'amount' AS amount,
                       to_jsonb(m)->>'meal_relation' AS meal_relation,
                       u.name AS marked_by_name
                FROM intakes i
                JOIN medications m ON m.id = i.medication_id
                LEFT JOIN users u ON u.id = i.marked_by
                WHERE i.circle_id = ? AND i.scheduled_at >= ? AND i.scheduled_at < ?
                ORDER BY i.scheduled_at, i.id
                """, (rs, row) -> map(rs, zone), circleId, Timestamp.from(from), Timestamp.from(until));
    }

    @Transactional
    public IntakeResponse mark(UUID circleId, UUID intakeId, MarkIntakeRequest request, String actorEmail) {
        UUID actorId = authorize(circleId, actorEmail);
        IntakeState found = lock(circleId, intakeId);
        if (found.status() != IntakeStatus.TAKEN && found.status() != IntakeStatus.SKIPPED) {
            if (found.scheduledAt().isAfter(Instant.now().plus(Duration.ofHours(2)))) {
                throw IntakeProblem.tooEarly();
            }
            jdbc.update("""
                    UPDATE intakes SET status = ?, marked_by = ?, marked_at = now(), note = ?
                    WHERE id = ?
                    """, request.status().name(), actorId, request.note(), intakeId);
        } else if (found.status() != request.status()) {
            // The OpenAPI contract permits correcting a previous mark.
            jdbc.update("""
                    UPDATE intakes SET status = ?, marked_by = ?, marked_at = now(), note = ?
                    WHERE id = ?
                    """, request.status().name(), actorId, request.note(), intakeId);
        }
        // An undelivered Telegram message from an old wave must not fire after marking.
        jdbc.update("""
                UPDATE notifications SET delivery_status = 'SKIPPED'
                WHERE intake_id = ? AND channel = 'TELEGRAM'
                  AND delivery_status = 'PENDING'
                  AND type IN ('INTAKE_REMINDER','INTAKE_ESCALATION')
                """, intakeId);
        return get(circleId, intakeId);
    }

    @Transactional
    public IntakeResponse recordAsNeeded(UUID circleId, AsNeededIntakeRequest request,
                                         UUID idempotencyKey, String actorEmail) {
        if (idempotencyKey == null) throw IntakeProblem.invalid("Idempotency-Key required");
        UUID actorId = authorize(circleId, actorEmail);
        Boolean exists = jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM medications WHERE id = ? AND circle_id = ? AND cancelled_at IS NULL)",
                Boolean.class, request.medicationId(), circleId);
        if (!Boolean.TRUE.equals(exists)) throw IntakeProblem.notFound();
        Boolean asNeeded = jdbc.query("""
                SELECT coalesce(
                    bool_or(coalesce(to_jsonb(ms)->>'as_needed',
                                     to_jsonb(ms)->>'asNeeded', 'false')::boolean), false)
                FROM medications m
                JOIN medication_schedules ms ON ms.medication_id = m.id
                WHERE m.id = ? AND m.circle_id = ? AND m.cancelled_at IS NULL
                """, rs -> rs.next() ? rs.getBoolean(1) : false, request.medicationId(), circleId);
        if (!Boolean.TRUE.equals(asNeeded)) {
            throw IntakeProblem.invalid("Препарат не предназначен для приёма по необходимости");
        }
        Instant time = request.takenAt() == null ? Instant.now() : request.takenAt();
        // Also prevents accidental recording in the distant future.
        if (time.isAfter(Instant.now().plus(2, java.time.temporal.ChronoUnit.MINUTES))) {
            throw IntakeProblem.invalid("takenAt не может быть в будущем");
        }
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO intakes (id, circle_id, medication_id, scheduled_at, as_needed,
                                     status, marked_by, marked_at, note, idempotency_key)
                VALUES (?, ?, ?, ?, true, 'TAKEN', ?, now(), ?, ?)
                ON CONFLICT (circle_id, idempotency_key) WHERE idempotency_key IS NOT NULL DO NOTHING
                """, id, circleId, request.medicationId(), Timestamp.from(time),
                actorId, request.note(), idempotencyKey);
        UUID result = jdbc.queryForObject("""
                SELECT id FROM intakes WHERE circle_id = ? AND idempotency_key = ?
                """, UUID.class, circleId, idempotencyKey);
        return get(circleId, result);
    }

    private IntakeState lock(UUID circleId, UUID intakeId) {
        List<IntakeState> found = jdbc.query("""
                SELECT scheduled_at, status FROM intakes
                WHERE circle_id = ? AND id = ? FOR UPDATE
                """, (rs, idx) -> new IntakeState(
                rs.getTimestamp("scheduled_at").toInstant(),
                IntakeStatus.valueOf(rs.getString("status"))), circleId, intakeId);
        if (found.isEmpty()) throw IntakeProblem.notFound();
        return found.get(0);
    }

    private IntakeResponse get(UUID circleId, UUID id) {
        List<IntakeResponse> matches = jdbc.query("""
                SELECT i.*, m.name AS medication_name, m.dosage AS dosage,
                       to_jsonb(m)->>'amount' AS amount,
                       to_jsonb(m)->>'meal_relation' AS meal_relation,
                       u.name AS marked_by_name
                FROM intakes i
                JOIN medications m ON m.id = i.medication_id
                LEFT JOIN users u ON u.id = i.marked_by
                WHERE i.circle_id = ? AND i.id = ?
                """, (rs, idx) -> map(rs, zone(circleId)), circleId, id);
        if (matches.isEmpty()) throw IntakeProblem.notFound();
        return matches.get(0);
    }

    private IntakeResponse map(java.sql.ResultSet rs, ZoneId zone) throws java.sql.SQLException {
        UUID id = rs.getObject("id", UUID.class);
        UUID circleId = rs.getObject("circle_id", UUID.class);
        Instant at = rs.getTimestamp("scheduled_at").toInstant();
        IntakeStatus status = IntakeStatus.valueOf(rs.getString("status"));
        UUID markedBy = rs.getObject("marked_by", UUID.class);
        var marker = markedBy == null ? null
                : new IntakeResponse.UserRef(markedBy, rs.getString("marked_by_name"));
        int lastWave = rs.getInt("last_wave");
        Timestamp marked = rs.getTimestamp("marked_at");
        int interval = jdbc.queryForObject("SELECT escalation_minutes FROM circles WHERE id = ?",
                Integer.class, circleId);
        List<IntakeResponse.EscalationStep> escalation = new java.util.ArrayList<>();
        if (!rs.getBoolean("as_needed")) {
            for (int wave = 0; wave <= 2; wave++) {
                if (status == IntakeStatus.TAKEN || status == IntakeStatus.SKIPPED) {
                    if (wave > lastWave) break; // Marking removes future planned steps.
                }
                List<IntakeResponse.UserRef> recipients = switch (wave) {
                    case 0 -> {
                        List<IntakeResponse.UserRef> recipient = members(circleId, "RECIPIENT");
                        yield recipient.isEmpty() ? members(circleId, "OWNER") : recipient;
                    }
                    case 1 -> members(circleId, "OWNER");
                    default -> jdbc.query("""
                            SELECT u.id, u.name FROM circle_members cm
                            JOIN users u ON u.id = cm.user_id WHERE cm.circle_id = ?
                            ORDER BY u.name
                            """, (row, index) -> new IntakeResponse.UserRef(
                            row.getObject("id", UUID.class), row.getString("name")), circleId);
                };
                escalation.add(new IntakeResponse.EscalationStep(wave,
                        at.plus((long) wave * interval, java.time.temporal.ChronoUnit.MINUTES),
                        wave <= lastWave, recipients));
            }
        }
        return new IntakeResponse(id, rs.getObject("medication_id", UUID.class),
                rs.getString("medication_name"), rs.getString("dosage"),
                rs.getString("amount"), rs.getString("meal_relation"),
                at, at.atZone(zone).toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")), status, marker,
                marked == null ? null : marked.toInstant(), rs.getString("note"),
                List.copyOf(escalation));
    }

    private List<IntakeResponse.UserRef> members(UUID circleId, String role) {
        return jdbc.query("""
                SELECT u.id, u.name FROM circle_members cm
                JOIN users u ON cm.user_id = u.id
                WHERE cm.circle_id = ? AND cm.role::text = ?
                ORDER BY u.name
                """, (row, idx) -> new IntakeResponse.UserRef(
                row.getObject("id", UUID.class), row.getString("name")), circleId, role);
    }

    private UUID authorize(UUID circleId, String email) {
        User actor = users.findByEmail(email).orElseThrow(UserNotFoundException::new);
        permissions.require(circleId, actor.getId(), PermissionMatrix.Section.CIRCLE,
                PermissionMatrix.Action.READ);
        return actor.getId();
    }

    private ZoneId zone(UUID circleId) {
        String timeZone = jdbc.queryForObject("SELECT time_zone FROM circles WHERE id = ?",
                String.class, circleId);
        return ZoneId.of(timeZone);
    }

    private record IntakeState(Instant scheduledAt, IntakeStatus status) { }
}
