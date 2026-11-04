-- Une tâche se fait une fois et ne se manque pas : la répétition appartient aux habitudes.
-- Une ancienne tâche récurrente devient une tâche ponctuelle sans échéance ; ses occurrences disparaissent.
DROP TABLE task_occurrence;
DROP TYPE occurrence_status;
ALTER TABLE task DROP COLUMN recurrence_rule_id;
DELETE FROM recurrence_rule r WHERE NOT EXISTS (SELECT 1 FROM habit h WHERE h.recurrence_rule_id = r.id);

-- EXACT : due_at est le moment choisi. END_OF_MONTH et END_OF_YEAR : due_at porte le dernier instant de la période.
ALTER TABLE task
    ADD COLUMN due_kind  TEXT NOT NULL DEFAULT 'EXACT' CHECK (due_kind IN ('EXACT', 'END_OF_MONTH', 'END_OF_YEAR')),
    ADD COLUMN remind_at TIMESTAMPTZ;

CREATE INDEX idx_task_user_remind_at ON task (user_id, remind_at);

-- goal_type : ce qui fait réussir un jour. times_per_week : la semaine est réussie avec N jours réussis.
ALTER TABLE habit
    ADD COLUMN goal_type      TEXT NOT NULL DEFAULT 'BINARY' CHECK (goal_type IN ('BINARY', 'AT_LEAST', 'AT_MOST', 'DURATION')),
    ADD COLUMN times_per_week SMALLINT CHECK (times_per_week BETWEEN 1 AND 7);

UPDATE habit SET goal_type = 'AT_LEAST' WHERE tracking_type <> 'BINARY';
