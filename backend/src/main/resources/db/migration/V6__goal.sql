CREATE TYPE priority AS ENUM ('LOW', 'MEDIUM', 'HIGH', 'URGENT');

-- CRUD minimal en V1, aucun planning automatique (plan §2.3).
CREATE TABLE goal (
    id                         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id                    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name                       TEXT        NOT NULL,
    priority                   priority    NOT NULL DEFAULT 'MEDIUM',
    time_constraints           JSONB,
    estimated_duration_minutes INT,
    status                     TEXT        NOT NULL DEFAULT 'ACTIVE',
    created_at                 TIMESTAMPTZ NOT NULL DEFAULT now()
);
