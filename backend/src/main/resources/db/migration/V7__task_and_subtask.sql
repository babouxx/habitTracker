CREATE TYPE task_status AS ENUM ('TODO', 'IN_PROGRESS', 'DONE', 'CANCELLED');

CREATE TABLE task (
    id                         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id                    BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    title                      TEXT        NOT NULL,
    description                TEXT,
    priority                   priority    NOT NULL DEFAULT 'MEDIUM',
    status                     task_status NOT NULL DEFAULT 'TODO',
    due_at                     TIMESTAMPTZ,
    estimated_duration_minutes INT,
    recurrence_rule_id         BIGINT REFERENCES recurrence_rule (id),
    goal_id                    BIGINT REFERENCES goal (id),
    category_id                BIGINT REFERENCES category (id),
    archived_at                TIMESTAMPTZ, -- suppression douce : l'historique des occurrences est conservé
    created_at                 TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                 TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_task_user_status ON task (user_id, status);
CREATE INDEX idx_task_user_due_at ON task (user_id, due_at);

CREATE TABLE subtask (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id  BIGINT  NOT NULL REFERENCES task (id) ON DELETE CASCADE,
    title    TEXT    NOT NULL,
    done     BOOLEAN NOT NULL DEFAULT false,
    position INT     NOT NULL DEFAULT 0
);

CREATE TABLE task_tag (
    task_id BIGINT REFERENCES task (id) ON DELETE CASCADE,
    tag_id  BIGINT REFERENCES tag (id) ON DELETE CASCADE,
    PRIMARY KEY (task_id, tag_id)
);
