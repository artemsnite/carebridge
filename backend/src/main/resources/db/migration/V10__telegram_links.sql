CREATE TABLE telegram_links (
                                user_id UUID PRIMARY KEY,
                                telegram_user_id BIGINT NOT NULL UNIQUE,
                                telegram_username VARCHAR(255),
                                chat_id BIGINT NOT NULL,
                                linked_at TIMESTAMPTZ NOT NULL DEFAULT now(),

                                CONSTRAINT telegram_links_user_fk
                                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE telegram_link_codes (
                                     id UUID PRIMARY KEY,
                                     user_id UUID NOT NULL,
                                     token_hash VARCHAR(64) UNIQUE NOT NULL,
                                     expires_at TIMESTAMPTZ NOT NULL,
                                     used_at TIMESTAMPTZ,
                                     created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

                                     CONSTRAINT telegram_link_codes_user_fk
                                         FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX telegram_link_codes_user_created_idx
    ON telegram_link_codes (user_id, created_at DESC);
