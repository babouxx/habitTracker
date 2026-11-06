-- Une habitude est archivée tant qu'elle a une période sans restored_on. Les jours de archived_on inclus
-- à restored_on exclu sont neutres pour le streak.
CREATE TABLE habit_archive_period (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    habit_id    BIGINT NOT NULL REFERENCES habit (id) ON DELETE CASCADE,
    archived_on DATE   NOT NULL,
    restored_on DATE,
    CHECK (restored_on IS NULL OR restored_on >= archived_on)
);
CREATE UNIQUE INDEX uq_habit_archive_period_open ON habit_archive_period (habit_id) WHERE restored_on IS NULL;

-- Les pauses passées ne sont pas connues : une habitude en pause est archivée à la date de migration.
INSERT INTO habit_archive_period (habit_id, archived_on)
SELECT id, CURRENT_DATE FROM habit WHERE NOT is_active;

ALTER TABLE habit DROP COLUMN is_active;
