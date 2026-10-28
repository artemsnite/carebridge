ALTER TABLE sos_alerts
    ADD COLUMN resolved_by UUID,
    ADD COLUMN cancelled_at TIMESTAMPTZ,
    ADD COLUMN cancelled_by UUID,
    ADD CONSTRAINT sos_alerts_resolved_by_fk
        FOREIGN KEY (resolved_by) REFERENCES users(id),
    ADD CONSTRAINT sos_alerts_cancelled_by_fk
        FOREIGN KEY (cancelled_by) REFERENCES users(id);
