-- События по контракту 0.5.0 (CAL-01, CAL-02): виды событий, место, событие без длительности.
ALTER TABLE events DROP CONSTRAINT events_kind_check;
UPDATE events SET kind = 'VISIT' WHERE kind IN ('RELATIVE_VISIT', 'CAREGIVER_VISIT');
UPDATE events SET kind = 'DOCTOR_HOME_VISIT' WHERE kind = 'HOME_DOCTOR';
ALTER TABLE events ADD CONSTRAINT events_kind_check
    CHECK (kind IN ('VISIT', 'DOCTOR_APPOINTMENT', 'DOCTOR_HOME_VISIT', 'EXAMINATION'));

ALTER TABLE events ADD COLUMN location VARCHAR(200);

-- Событие без времени окончания хранится с end_at = start_at.
-- Безымянная проверка «end_at > start_at» из V18 — ищем её по определению.
DO $$
DECLARE
    name TEXT;
BEGIN
    SELECT conname INTO name FROM pg_constraint
    WHERE conrelid = 'events'::regclass AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%end_at > start_at%';
    IF name IS NOT NULL THEN
        EXECUTE format('ALTER TABLE events DROP CONSTRAINT %I', name);
    END IF;
END $$;
ALTER TABLE events ADD CONSTRAINT events_time_check CHECK (end_at >= start_at);
