ALTER TABLE circles
    ADD COLUMN birth_date DATE,
    ADD COLUMN address VARCHAR(300),
    ADD COLUMN phone VARCHAR(20),
    ADD COLUMN photo_key VARCHAR(500);

CREATE TABLE medical_cards (
    circle_id UUID PRIMARY KEY,
    diagnoses TEXT[] NOT NULL DEFAULT '{}',
    allergies TEXT[] NOT NULL DEFAULT '{}',
    blood_type VARCHAR(20),
    oms_policy_number VARCHAR(16),
    notes VARCHAR(2000),
    updated_at TIMESTAMPTZ,
    updated_by UUID,

    CONSTRAINT medical_cards_circle_fk
        FOREIGN KEY (circle_id) REFERENCES circles(id) ON DELETE CASCADE,
    CONSTRAINT medical_cards_blood_type_check CHECK (
        blood_type IS NULL OR blood_type IN (
            'O_POSITIVE', 'O_NEGATIVE',
            'A_POSITIVE', 'A_NEGATIVE',
            'B_POSITIVE', 'B_NEGATIVE',
            'AB_POSITIVE', 'AB_NEGATIVE'
        )
    ),
    CONSTRAINT medical_cards_oms_policy_number_check CHECK (
        oms_policy_number IS NULL OR oms_policy_number ~ '^[0-9]{16}$'
    ),
    CONSTRAINT medical_cards_updated_by_fk
        FOREIGN KEY (updated_by) REFERENCES users(id)
);

CREATE TYPE contact_kind AS ENUM (
    'DOCTOR',
    'CLINIC',
    'CAREGIVER',
    'NEIGHBOR',
    'EMERGENCY',
    'OTHER'
);

CREATE TABLE circle_contacts (
    id UUID PRIMARY KEY,
    circle_id UUID NOT NULL,
    kind contact_kind NOT NULL,
    name VARCHAR(150) NOT NULL,
    phone VARCHAR(16),
    address VARCHAR(300),
    note VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT circle_contacts_circle_fk
        FOREIGN KEY (circle_id) REFERENCES circles(id) ON DELETE CASCADE,
    CONSTRAINT circle_contacts_phone_check CHECK (
        phone IS NULL OR phone ~ '^\+?[0-9]{10,15}$'
    )
);

CREATE INDEX circle_contacts_circle_created_idx
    ON circle_contacts (circle_id, created_at, id);
