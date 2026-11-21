-- NOTIF-07: a durable notification/outbox per event, recipient and channel.
-- The event key includes the wave/occurrence when an event produces several notices.
CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    event_key VARCHAR(200) NOT NULL,
    circle_id UUID NOT NULL REFERENCES circles(id) ON DELETE CASCADE,
    recipient_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    channel VARCHAR(16) NOT NULL CHECK (channel IN ('APP', 'TELEGRAM')),
    type VARCHAR(32) NOT NULL CHECK (type IN (
        'INTAKE_REMINDER', 'INTAKE_ESCALATION', 'SOS_ALERT',
        'SOS_RESPONSE', 'SOS_RESOLVED', 'MEMBER_JOINED'
    )),
    title VARCHAR(255) NOT NULL,
    body TEXT,
    intake_id UUID,
    alert_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    read_at TIMESTAMPTZ,
    delivery_status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
        CHECK (delivery_status IN ('PENDING', 'SENT', 'SKIPPED')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    delivered_at TIMESTAMPTZ,

    CONSTRAINT notifications_event_recipient_channel_unique
        UNIQUE (event_key, recipient_id, channel),
    CONSTRAINT notifications_app_delivery_check
        CHECK (channel <> 'APP' OR delivery_status = 'SENT')
);

CREATE INDEX notifications_recipient_created_idx
    ON notifications (recipient_id, created_at DESC, id DESC)
    WHERE channel = 'APP';

CREATE INDEX notifications_telegram_pending_idx
    ON notifications (next_attempt_at, created_at)
    WHERE channel = 'TELEGRAM' AND delivery_status = 'PENDING';
