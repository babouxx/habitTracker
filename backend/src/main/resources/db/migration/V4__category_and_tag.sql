-- Category = 1 par Task/Habit (agrégation de score sans double comptage), Tag = N-N libre (plan §12.2).
-- Les tables de liaison task_tag / habit_tag sont créées avec task (V7) et habit (V9).
CREATE TABLE category (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name    TEXT   NOT NULL,
    color   TEXT   NOT NULL,
    UNIQUE (user_id, name)
);

CREATE TABLE tag (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name    TEXT   NOT NULL,
    color   TEXT   NOT NULL,
    UNIQUE (user_id, name)
);
