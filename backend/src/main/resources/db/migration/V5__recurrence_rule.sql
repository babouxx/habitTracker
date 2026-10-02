CREATE TYPE recurrence_type AS ENUM ('DAILY', 'WEEKLY', 'MONTHLY', 'CUSTOM');

-- Immuable : une modification crée une nouvelle ligne et renseigne superseded_by_id sur l'ancienne.
-- MONTHLY se décline en jour fixe (month_day) ou en "Ne jour de semaine" (month_week_ordinal + month_week_day).
CREATE TABLE recurrence_rule (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id            BIGINT          NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    type               recurrence_type NOT NULL,
    interval_days      INT CHECK (interval_days > 0),
    days_of_week       SMALLINT[],     -- ISO : lundi = 1 ... dimanche = 7
    month_day          SMALLINT CHECK (month_day BETWEEN 1 AND 31),
    month_week_ordinal SMALLINT CHECK (month_week_ordinal BETWEEN 1 AND 5),
    month_week_day     SMALLINT CHECK (month_week_day BETWEEN 1 AND 7),
    start_date         DATE            NOT NULL,
    end_date           DATE CHECK (end_date >= start_date),
    occurrence_count   INT CHECK (occurrence_count > 0),
    superseded_by_id   BIGINT REFERENCES recurrence_rule (id),
    created_at         TIMESTAMPTZ     NOT NULL DEFAULT now()
);

CREATE INDEX idx_recurrence_rule_end_date ON recurrence_rule (end_date);
