CREATE TYPE habit_tracking_type AS ENUM ('BINARY', 'QUANTITATIVE', 'SCALE');

-- current_streak, best_streak, stock de gels : dénormalisés, source de vérité en lecture (plan §7).
CREATE TABLE habit (
    id                            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id                       BIGINT              NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name                          TEXT                NOT NULL,
    category_id                   BIGINT REFERENCES category (id),
    goal_id                       BIGINT REFERENCES goal (id),
    recurrence_rule_id            BIGINT REFERENCES recurrence_rule (id),
    tracking_type                 habit_tracking_type NOT NULL,
    target_value                  NUMERIC(10, 2),
    unit                          TEXT,
    scale_min                     SMALLINT,
    scale_max                     SMALLINT,
    current_streak                INT                 NOT NULL DEFAULT 0,
    best_streak                   INT                 NOT NULL DEFAULT 0,
    streak_freeze_stock           SMALLINT            NOT NULL DEFAULT 0 CHECK (streak_freeze_stock BETWEEN 0 AND 2),
    streak_days_since_last_freeze SMALLINT            NOT NULL DEFAULT 0,
    is_active                     BOOLEAN             NOT NULL DEFAULT true,
    created_at                    TIMESTAMPTZ         NOT NULL DEFAULT now(),
    updated_at                    TIMESTAMPTZ         NOT NULL DEFAULT now()
);

CREATE INDEX idx_habit_user ON habit (user_id);

CREATE TABLE habit_tag (
    habit_id BIGINT REFERENCES habit (id) ON DELETE CASCADE,
    tag_id   BIGINT REFERENCES tag (id) ON DELETE CASCADE,
    PRIMARY KEY (habit_id, tag_id)
);

CREATE TYPE habit_entry_status AS ENUM ('DONE', 'MISSED', 'SKIPPED', 'FROZEN');
CREATE TYPE habit_entry_source AS ENUM ('USER', 'SYSTEM_MISSED', 'SYSTEM_FREEZE');

CREATE TABLE habit_entry (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    habit_id   BIGINT             NOT NULL REFERENCES habit (id) ON DELETE CASCADE,
    user_id    BIGINT             NOT NULL REFERENCES app_user (id),
    entry_date DATE               NOT NULL,
    status     habit_entry_status NOT NULL,
    source     habit_entry_source NOT NULL DEFAULT 'USER',
    value      NUMERIC(10, 2),
    note       TEXT,
    created_at TIMESTAMPTZ        NOT NULL DEFAULT now(),
    UNIQUE (habit_id, entry_date) -- idempotence du batch, comme task_occurrence
);
