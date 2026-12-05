CREATE TABLE tasks (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    due_at TIMESTAMPTZ,
    category VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_by UUID NOT NULL REFERENCES users(id),
    assignee_id UUID REFERENCES users(id),
    photo_key VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    CHECK (category IN ('SHOPPING', 'PAYMENT', 'REPAIR', 'DOCUMENTS', 'MEDICAL')),
    CHECK (
        (status = 'OPEN' AND assignee_id IS NULL AND completed_at IS NULL)
        OR (status = 'IN_PROGRESS' AND assignee_id IS NOT NULL AND completed_at IS NULL)
        OR (status = 'COMPLETED' AND assignee_id IS NOT NULL AND completed_at IS NOT NULL)
    ),
    CHECK (photo_key IS NULL OR status = 'COMPLETED')
);

CREATE INDEX tasks_circle_created_idx ON tasks (circle_id, created_at DESC, id);
