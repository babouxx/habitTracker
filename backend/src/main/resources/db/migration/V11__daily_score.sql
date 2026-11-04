-- global_score NULL = jour neutre (rien de prévu), jamais confondu avec un vrai 0.
CREATE TABLE daily_score (
    user_id            BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    score_date         DATE        NOT NULL,
    global_score       NUMERIC(5, 2) CHECK (global_score BETWEEN 0 AND 100),
    category_breakdown JSONB       NOT NULL DEFAULT '{}',
    computed_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, score_date)
);
