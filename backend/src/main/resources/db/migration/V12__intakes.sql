-- MED-04–06. Version 13 follows V11__medications and V12__notifications
-- in the actual shared migration history (not the stale sprint table).
ALTER TABLE circles
    ADD COLUMN escalation_minutes INTEGER NOT NULL DEFAULT 30
    CONSTRAINT circles_escalation_minutes_range CHECK (escalation_minutes BETWEEN 1 AND 240);

CREATE TABLE intakes (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    medication_id UUID NOT NULL REFERENCES medications(id),
    scheduled_at TIMESTAMPTZ NOT NULL,
    as_needed BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(16) NOT NULL DEFAULT 'SCHEDULED'
        CHECK (status IN ('SCHEDULED', 'DUE', 'TAKEN', 'SKIPPED')),
    -- -1 = no notifications, 0 = reminder, 1/2 = escalation waves.
    last_wave SMALLINT NOT NULL DEFAULT -1 CHECK (last_wave BETWEEN -1 AND 2),
    marked_by UUID REFERENCES users(id),
    marked_at TIMESTAMPTZ,
    note VARCHAR(300),
    idempotency_key UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT intakes_mark_consistency CHECK (
        (status IN ('TAKEN', 'SKIPPED') AND marked_at IS NOT NULL AND marked_by IS NOT NULL)
        OR (status IN ('SCHEDULED', 'DUE') AND marked_at IS NULL AND marked_by IS NULL)
    ),
    CONSTRAINT intakes_as_needed_state CHECK (NOT as_needed OR status IN ('TAKEN', 'SKIPPED'))
);

CREATE UNIQUE INDEX intakes_scheduled_unique
    ON intakes (medication_id, scheduled_at) WHERE as_needed = FALSE;
CREATE UNIQUE INDEX intakes_idempotency_unique
    ON intakes (circle_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
CREATE INDEX intakes_due_idx ON intakes (scheduled_at, id)
    WHERE status IN ('SCHEDULED', 'DUE') AND as_needed = FALSE;
CREATE INDEX intakes_circle_date_idx ON intakes (circle_id, scheduled_at, id);
