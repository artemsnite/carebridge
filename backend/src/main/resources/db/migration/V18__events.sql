CREATE TABLE events (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    created_by UUID NOT NULL REFERENCES users(id),
    title VARCHAR(200) NOT NULL,
    kind VARCHAR(32) NOT NULL CHECK (kind IN (
        'RELATIVE_VISIT', 'CAREGIVER_VISIT', 'DOCTOR_APPOINTMENT', 'HOME_DOCTOR', 'EXAMINATION'
    )),
    description VARCHAR(1000),
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    recurrence_type VARCHAR(16) CHECK (recurrence_type IN ('WEEKLY', 'INTERVAL')),
    recurrence_days VARCHAR(100),
    recurrence_interval INTEGER CHECK (recurrence_interval BETWEEN 1 AND 365),
    recurrence_until DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (end_at > start_at),
    CHECK (
        (recurrence_type IS NULL AND recurrence_days IS NULL
            AND recurrence_interval IS NULL AND recurrence_until IS NULL)
        OR (recurrence_type = 'WEEKLY' AND recurrence_days IS NOT NULL
            AND recurrence_days <> '' AND recurrence_interval IS NULL)
        OR (recurrence_type = 'INTERVAL' AND recurrence_interval IS NOT NULL
            AND recurrence_days IS NULL)
    )
);

CREATE TABLE event_participants (
    event_id UUID NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id),
    PRIMARY KEY (event_id, user_id)
);

CREATE INDEX events_circle_start_idx ON events(circle_id, start_at);
CREATE INDEX event_participants_user_idx ON event_participants(user_id);
