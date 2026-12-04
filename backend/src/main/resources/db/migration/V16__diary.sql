CREATE TABLE diary_entries (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL,
    text VARCHAR(2000),
    mood INTEGER CHECK (mood BETWEEN 1 AND 5),
    sos_alert_id UUID UNIQUE REFERENCES sos_alerts(id) ON DELETE SET NULL
);

CREATE INDEX diary_entries_circle_created_idx
    ON diary_entries (circle_id, created_at DESC, id DESC);

CREATE TABLE vitals (
    diary_entry_id UUID PRIMARY KEY REFERENCES diary_entries(id) ON DELETE CASCADE,
    systolic INTEGER CHECK (systolic BETWEEN 60 AND 250),
    diastolic INTEGER CHECK (diastolic BETWEEN 30 AND 150),
    pulse INTEGER CHECK (pulse BETWEEN 30 AND 220),
    temperature NUMERIC CHECK (temperature BETWEEN 30 AND 45),
    glucose NUMERIC CHECK (glucose BETWEEN 1 AND 40),
    weight NUMERIC CHECK (weight BETWEEN 20 AND 300),
    saturation INTEGER CHECK (saturation BETWEEN 50 AND 100)
);
