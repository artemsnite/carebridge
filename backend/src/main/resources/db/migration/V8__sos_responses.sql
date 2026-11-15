ALTER TABLE sos_alerts
    ADD COLUMN resolution_comment VARCHAR(500);

CREATE TABLE sos_responses (
                               id UUID PRIMARY KEY,
                               alert_id UUID NOT NULL,
                               user_id UUID NOT NULL,
                               kind VARCHAR(20) NOT NULL,
                               responded_at TIMESTAMPTZ NOT NULL DEFAULT now(),

                               CONSTRAINT sos_responses_alert_user_unique
                                   UNIQUE (alert_id, user_id),

                               CONSTRAINT sos_responses_kind_check
                                   CHECK (kind IN ('GOING', 'CALLING', 'UNAVAILABLE')),

                               FOREIGN KEY (alert_id) REFERENCES sos_alerts(id) ON DELETE CASCADE,
                               FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE INDEX sos_responses_alert_idx ON sos_responses (alert_id);