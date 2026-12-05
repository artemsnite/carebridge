CREATE TABLE duties (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    created_by UUID NOT NULL REFERENCES users(id),
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    days_of_week VARCHAR(30) NOT NULL,
    valid_from DATE NOT NULL,
    valid_until DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT duties_member_fk FOREIGN KEY (circle_id, user_id)
        REFERENCES circle_members(circle_id, user_id) ON DELETE CASCADE,
    CONSTRAINT duties_times CHECK (start_time < end_time),
    CONSTRAINT duties_dates CHECK (valid_until IS NULL OR valid_until >= valid_from)
);
CREATE INDEX duties_circle_range_idx ON duties(circle_id, valid_from, valid_until);
