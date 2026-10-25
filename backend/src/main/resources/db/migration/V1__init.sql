CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(100) NOT NULL,
    time_zone VARCHAR(100) NOT NULL DEFAULT 'Europe/Moscow',
    accepted_terms_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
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
    FOREIGN KEY (circle_id) REFERENCES circles(id),
    FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE sos_alerts (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL,
    created_by UUID NOT NULL,
    status sos_status NOT NULL DEFAULT 'ACTIVE',
    comment VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    FOREIGN KEY (circle_id) REFERENCES circles(id),
    FOREIGN KEY (created_by) REFERENCES users(id)
);
