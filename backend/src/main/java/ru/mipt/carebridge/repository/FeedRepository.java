package ru.mipt.carebridge.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ru.mipt.carebridge.entity.Circle;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface FeedRepository extends Repository<Circle, UUID> {

    @Query(value = """
            WITH visit_rules AS (
                SELECT e.id, e.title, e.description, e.start_at,
                       e.recurrence_type, e.recurrence_days, e.recurrence_interval, c.time_zone,
                       e.start_at AT TIME ZONE c.time_zone AS local_start,
                       LEAST(e.recurrence_until, CAST(statement_timestamp() AT TIME ZONE c.time_zone AS date))
                           AS last_day
                FROM events e
                JOIN circles c ON c.id = e.circle_id
                WHERE e.circle_id = :circleId AND e.kind = 'VISIT'
            ), visits AS (
                SELECT id, title, description, start_at AS occurred_at, '' AS suffix
                FROM visit_rules WHERE recurrence_type IS NULL AND start_at <= statement_timestamp()
                UNION ALL
                SELECT v.id, v.title, v.description, occurrence.occurred_at,
                       ':' || extract(epoch FROM occurrence.occurred_at)
                FROM visit_rules v
                CROSS JOIN LATERAL generate_series(0, v.last_day - CAST(v.local_start AS date),
                    coalesce(v.recurrence_interval, 1)) AS days(day_offset)
                CROSS JOIN LATERAL (VALUES (v.local_start + days.day_offset * interval '1 day'))
                    AS local_visit(starts_at)
                -- При переводе часов назад, как в CalendarRecurrence, берём первое вхождение.
                CROSS JOIN LATERAL (VALUES (local_visit.starts_at AT TIME ZONE v.time_zone,
                    ((local_visit.starts_at - interval '1 day') AT TIME ZONE v.time_zone) + interval '24 hours'))
                    AS offsets(current_day, previous_day)
                CROSS JOIN LATERAL (VALUES (
                    CASE WHEN offsets.previous_day AT TIME ZONE v.time_zone = local_visit.starts_at
                         THEN least(offsets.current_day, offsets.previous_day)
                         ELSE offsets.current_day END
                )) AS occurrence(occurred_at)
                WHERE v.recurrence_type IS NOT NULL AND occurrence.occurred_at <= statement_timestamp()
                  AND (v.recurrence_type = 'INTERVAL'
                      OR (ARRAY['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'])
                          [CAST(extract(isodow FROM local_visit.starts_at) AS integer)]
                          = ANY(string_to_array(v.recurrence_days, ',')))
            ), items AS (
                SELECT 'INTAKE:' || i.id AS id, 'INTAKE' AS type, i.id AS source_id,
                       i.marked_at AS occurred_at, i.marked_by AS actor_id,
                       CASE i.status WHEN 'TAKEN' THEN 'Принят препарат: '
                                     ELSE 'Пропущен приём: ' END || m.name AS title,
                       i.note AS body
                FROM intakes i
                JOIN medications m ON m.id = i.medication_id AND m.circle_id = i.circle_id
                WHERE i.circle_id = :circleId AND i.marked_at IS NOT NULL
                UNION ALL
                SELECT 'DIARY:' || d.id, 'DIARY', d.id, d.created_at, d.author_id,
                       CASE d.kind WHEN 'WELLBEING' THEN 'Отметка о самочувствии'
                                   WHEN 'SOS_RESOLVED' THEN 'Тревога закрыта'
                                   ELSE 'Запись в дневнике' END,
                       nullif(concat_ws(' · ', d.text,
                           'Самочувствие ' || d.mood || ' из 5',
                           'давление ' || v.systolic || '/' || v.diastolic,
                           'пульс ' || v.pulse), '')
                FROM diary_entries d
                LEFT JOIN vitals v ON v.diary_entry_id = d.id
                WHERE d.circle_id = :circleId
                UNION ALL
                SELECT 'VISIT:' || id || suffix, 'VISIT', id, occurred_at, NULL, title, description
                FROM visits
                UNION ALL
                SELECT 'TASK:' || t.id || ':' || action.kind, 'TASK', t.id,
                       action.occurred_at, action.actor_id, action.title_prefix || t.title, t.description
                FROM tasks t
                CROSS JOIN LATERAL (VALUES
                    ('CREATED', t.created_at, t.created_by, 'Создана задача: '),
                    ('TAKEN', t.taken_at, t.assignee_id, 'Взята задача: '),
                    ('COMPLETED', t.completed_at, t.assignee_id, 'Выполнена задача: ')
                ) AS action(kind, occurred_at, actor_id, title_prefix)
                WHERE t.circle_id = :circleId AND action.occurred_at IS NOT NULL
                UNION ALL
                SELECT 'SOS:' || s.id, 'SOS', s.id, s.created_at, s.created_by, 'Тревога', s.comment
                FROM sos_alerts s
                WHERE s.circle_id = :circleId
            )
            SELECT items.id, items.type, items.source_id AS "sourceId",
                   items.occurred_at AS "occurredAt", items.actor_id AS "actorId",
                   u.name AS "actorName", items.title, items.body
            FROM items
            LEFT JOIN users u ON u.id = items.actor_id
            WHERE CAST(:before AS timestamptz) IS NULL
               OR (items.occurred_at, items.id COLLATE "C") < (:before, :beforeId)
            ORDER BY items.occurred_at DESC, items.id COLLATE "C" DESC
            """, nativeQuery = true)
    List<FeedRow> findPage(
            @Param("circleId") UUID circleId,
            @Param("before") Instant before,
            @Param("beforeId") String beforeId,
            Pageable page
    );

    interface FeedRow {
        String getId();
        String getType();
        UUID getSourceId();
        Instant getOccurredAt();
        UUID getActorId();
        String getActorName();
        String getTitle();
        String getBody();
    }
}
