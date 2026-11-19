CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_key TEXT NOT NULL,
    recipient_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    channel TEXT NOT NULL CHECK (channel IN ('IN_APP', 'TELEGRAM')),
    circle_id UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    type TEXT NOT NULL,
    title TEXT NOT NULL,
    body TEXT,
    intake_id UUID,
    alert_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at TIMESTAMPTZ,
    UNIQUE (event_key, recipient_id, channel)
);

CREATE INDEX notifications_in_app_page_idx
    ON notifications (recipient_id, created_at DESC, id DESC)
    WHERE channel = 'IN_APP';

CREATE INDEX notifications_in_app_unread_idx
    ON notifications (recipient_id, created_at DESC, id DESC)
    WHERE channel = 'IN_APP' AND read_at IS NULL;
