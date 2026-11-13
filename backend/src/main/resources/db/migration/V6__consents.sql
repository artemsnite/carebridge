CREATE TABLE consents (
                          id UUID PRIMARY KEY,
                          circle_id UUID NOT NULL,
                          granted_by VARCHAR(32) NOT NULL,
                          method VARCHAR(32) NOT NULL,
                          granted_at TIMESTAMPTZ NOT NULL,
                          note VARCHAR(500),
                          recorded_by UUID NOT NULL,
                          recorded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
                          revoked_at TIMESTAMPTZ,

                          CONSTRAINT consents_circle_fk
                              FOREIGN KEY (circle_id) REFERENCES circles(id) ON DELETE CASCADE,

                          CONSTRAINT consents_recorded_by_fk
                              FOREIGN KEY (recorded_by) REFERENCES users(id),

                          CONSTRAINT consents_granted_by_check
                              CHECK (granted_by IN ('CARE_RECIPIENT', 'LEGAL_REPRESENTATIVE')),

                          CONSTRAINT consents_method_check
                              CHECK (method IN ('SIGNED_PAPER', 'IN_APP'))
);

CREATE INDEX consents_circle_recorded_idx
    ON consents (circle_id, recorded_at DESC);