-- Дневник по контракту 0.5.0: вид записи, время правки и допустимые диапазоны показателей (LOG-01, LOG-02).
ALTER TABLE diary_entries
    ADD COLUMN kind VARCHAR(16) NOT NULL DEFAULT 'NOTE'
        CHECK (kind IN ('NOTE', 'WELLBEING', 'SOS_RESOLVED')),
    ADD COLUMN updated_at TIMESTAMPTZ;

UPDATE diary_entries SET kind = 'SOS_RESOLVED' WHERE sos_alert_id IS NOT NULL;

-- Записи «Как я себя чувствую» до этой миграции: только оценка, без текста и показателей.
UPDATE diary_entries d SET kind = 'WELLBEING'
WHERE d.sos_alert_id IS NULL AND d.text IS NULL AND d.mood IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM vitals v WHERE v.diary_entry_id = d.id);

ALTER TABLE vitals
    DROP CONSTRAINT vitals_systolic_check,
    DROP CONSTRAINT vitals_diastolic_check,
    DROP CONSTRAINT vitals_temperature_check,
    DROP CONSTRAINT vitals_glucose_check,
    ADD CONSTRAINT vitals_systolic_check CHECK (systolic BETWEEN 50 AND 260),
    ADD CONSTRAINT vitals_diastolic_check CHECK (diastolic BETWEEN 30 AND 160),
    ADD CONSTRAINT vitals_temperature_check CHECK (temperature BETWEEN 34 AND 42.5),
    ADD CONSTRAINT vitals_glucose_check CHECK (glucose BETWEEN 1 AND 35);
