CREATE TABLE invitations (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL,
    created_by UUID NOT NULL,
    token_hash VARCHAR(64) UNIQUE NOT NULL,
    email VARCHAR(255),
    role member_role NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    accepted_by UUID,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT invitations_accepted_by_fk
        FOREIGN KEY (accepted_by) REFERENCES users(id),

    FOREIGN KEY (circle_id) REFERENCES circles(id) ON DELETE CASCADE,
    FOREIGN KEY (created_by) REFERENCES users(id),

    CONSTRAINT invitations_single_terminal_state
        CHECK (accepted_at IS NULL OR revoked_at IS NULL)
);

CREATE INDEX invitations_circle_created_idx
    ON invitations (circle_id, created_at DESC);
