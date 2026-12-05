CREATE TABLE medications (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    form VARCHAR(16) NOT NULL,
    dosage VARCHAR(50) NOT NULL,
    amount VARCHAR(50),
    meal_relation VARCHAR(16) NOT NULL,
    note VARCHAR(500),
    photo_key VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    cancelled_at TIMESTAMPTZ
);

CREATE INDEX medications_active_circle_idx
    ON medications (circle_id, name, id) WHERE cancelled_at IS NULL;

-- Recurring rules use the circle's calendar. A specific occurrence is an
-- instant in UTC, calculated with the offset in effect on its local date.
CREATE TABLE medication_schedules (
    medication_id UUID PRIMARY KEY REFERENCES medications(id) ON DELETE CASCADE,
    as_needed BOOLEAN NOT NULL,
    times TEXT[] NOT NULL,
    days_of_week INTEGER[] NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE,
    CHECK (end_date IS NULL OR end_date >= start_date),
    CHECK (cardinality(days_of_week) <= 7 AND days_of_week <@ ARRAY[1, 2, 3, 4, 5, 6, 7]),
    CHECK (
        (as_needed AND cardinality(times) = 0 AND cardinality(days_of_week) = 0)
        OR (NOT as_needed AND cardinality(times) BETWEEN 1 AND 12)
    )
);
