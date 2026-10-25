CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    time_zone VARCHAR(100) NOT NULL DEFAULT 'Europe/Moscow',
    accepted_terms_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    email_verified BOOLEAN NOT NULL DEFAULT false
);

CREATE TABLE circles (
     id UUID PRIMARY KEY,
     name VARCHAR(255) NOT NULL,
     care_recipient_name VARCHAR(255) NOT NULL,
     time_zone VARCHAR(100) NOT NULL DEFAULT 'Europe/Moscow',
     created_by UUID NOT NULL,
     created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

     FOREIGN KEY (created_by) REFERENCES users(id)
);

CREATE TYPE member_role AS ENUM (
    'OWNER',
    'RELATIVE',
    'CAREGIVER',
    'RECIPIENT'
);

CREATE TYPE sos_status AS ENUM (
    'ACTIVE',
    'RESOLVED',
    'CANCELLED'
);

CREATE TABLE circle_members (
    circle_id UUID NOT NULL,
    user_id UUID NOT NULL,
    role member_role NOT NULL,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    PRIMARY KEY (circle_id, user_id),
    FOREIGN KEY (circle_id) REFERENCES circles(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE UNIQUE INDEX circle_members_one_owner ON circle_members (circle_id) WHERE role = 'OWNER';
CREATE INDEX circle_members_user_idx ON circle_members (user_id);


CREATE TABLE sos_alerts (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL,
    created_by UUID NOT NULL,
    status sos_status NOT NULL DEFAULT 'ACTIVE',
    comment VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at TIMESTAMPTZ,
    idempotency_key UUID NOT NULL,

    CONSTRAINT sos_alerts_idempotency UNIQUE (circle_id, idempotency_key),
    FOREIGN KEY (circle_id) REFERENCES circles(id) ON DELETE CASCADE,
    FOREIGN KEY (created_by) REFERENCES users(id)
);

CREATE INDEX sos_alerts_circle_created_idx ON sos_alerts (circle_id, created_at DESC);
