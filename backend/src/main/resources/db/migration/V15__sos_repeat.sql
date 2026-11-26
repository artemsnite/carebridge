ALTER TABLE sos_alerts
    ADD COLUMN repeat_notified_at TIMESTAMPTZ;

UPDATE sos_alerts SET repeat_notified_at = now();

CREATE INDEX sos_alerts_repeat_due_idx
    ON sos_alerts (created_at, id)
    WHERE status = 'ACTIVE' AND repeat_notified_at IS NULL;
