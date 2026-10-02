CREATE TABLE app_user (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         CITEXT      NOT NULL UNIQUE,
    password_hash TEXT        NOT NULL,
    theme         TEXT        NOT NULL DEFAULT 'system' CHECK (theme IN ('light', 'dark', 'system')),
    timezone      TEXT        NOT NULL DEFAULT 'Europe/Paris',
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
