-- Задачи по контракту 0.5.0 (TASK-01–03): статус DONE, срок — день в поясе подопечного,
-- кто назначил исполнителя, фото результата до отметки «Выполнена», уведомление о назначении.

-- Безымянные проверки статуса и фото из V17 ищем по определению.
DO $$
DECLARE
    name TEXT;
BEGIN
    FOR name IN
        SELECT conname FROM pg_constraint
        WHERE conrelid = 'tasks'::regclass AND contype = 'c'
          AND (pg_get_constraintdef(oid) LIKE '%COMPLETED%' OR pg_get_constraintdef(oid) LIKE '%photo_key%')
    LOOP
        EXECUTE format('ALTER TABLE tasks DROP CONSTRAINT %I', name);
    END LOOP;
END $$;

UPDATE tasks SET status = 'DONE' WHERE status = 'COMPLETED';

ALTER TABLE tasks
    ADD CONSTRAINT tasks_status_check CHECK (
        (status = 'OPEN' AND assignee_id IS NULL AND completed_at IS NULL)
        OR (status = 'IN_PROGRESS' AND assignee_id IS NOT NULL AND completed_at IS NULL)
        OR (status = 'DONE' AND assignee_id IS NOT NULL AND completed_at IS NOT NULL)
    ),
    -- фото загружает исполнитель до «Выполнена»
    ADD CONSTRAINT tasks_photo_check CHECK (photo_key IS NULL OR status <> 'OPEN'),
    ADD COLUMN due_date DATE,
    ADD COLUMN assigned_by UUID REFERENCES users(id),
    ALTER COLUMN description TYPE VARCHAR(2000);

UPDATE tasks t SET due_date = CAST(t.due_at AT TIME ZONE c.time_zone AS date)
FROM circles c WHERE c.id = t.circle_id AND t.due_at IS NOT NULL;
ALTER TABLE tasks DROP COLUMN due_at;

-- у уже назначенных задач назначившим считаем автора, у взятых — исполнителя
UPDATE tasks SET assigned_by = coalesce(CASE WHEN taken_at IS NOT NULL THEN assignee_id END, created_by)
WHERE assignee_id IS NOT NULL;

ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check
    CHECK (type IN (
        'INTAKE_REMINDER', 'INTAKE_ESCALATION', 'SOS_ALERT', 'SOS_RESPONSE',
        'SOS_RESOLVED', 'MEMBER_JOINED', 'EVENT_REMINDER', 'TASK_ASSIGNED'
    ));
