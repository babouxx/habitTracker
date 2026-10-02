-- Pas de POSTPONED : une occurrence récurrente ne se reporte jamais (plan §12.3).
CREATE TYPE occurrence_status AS ENUM ('PENDING', 'DONE', 'MISSED', 'SKIPPED');

CREATE TABLE task_occurrence (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id            BIGINT            NOT NULL REFERENCES task (id) ON DELETE CASCADE,
    recurrence_rule_id BIGINT REFERENCES recurrence_rule (id), -- version de la règle qui a produit la ligne
    user_id            BIGINT            NOT NULL REFERENCES app_user (id),
    occurrence_date    DATE              NOT NULL,
    status             occurrence_status NOT NULL DEFAULT 'PENDING',
    created_at         TIMESTAMPTZ       NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ       NOT NULL DEFAULT now(),
    UNIQUE (task_id, occurrence_date) -- pierre angulaire de l'idempotence du batch
);

CREATE INDEX idx_task_occurrence_user_date ON task_occurrence (user_id, occurrence_date);
