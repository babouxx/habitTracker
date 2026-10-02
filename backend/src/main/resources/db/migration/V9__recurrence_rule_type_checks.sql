-- Une règle ne porte que les champs propres à son type, les autres restent NULL (même invariant que le record
-- RecurrenceRule côté domaine). Sans ça, une ligne WEEKLY sans jours ou MONTHLY sans jour fixe ni "Ne jour"
-- passerait en base et ne planterait qu'à la lecture, dans RecurrenceRuleEntity.toDomain().
-- MONTHLY : soit month_day (jour fixe), soit month_week_ordinal + month_week_day ("le 2e mardi"), jamais les deux.
ALTER TABLE recurrence_rule ADD CONSTRAINT recurrence_rule_fields_match_type CHECK (
    CASE type
        WHEN 'DAILY' THEN
            num_nonnulls(interval_days, days_of_week, month_day, month_week_ordinal, month_week_day) = 0
        WHEN 'WEEKLY' THEN
            days_of_week IS NOT NULL
            AND cardinality(days_of_week) > 0
            AND days_of_week <@ '{1,2,3,4,5,6,7}'::SMALLINT[] -- ISO, et un élément NULL ne satisfait jamais <@
            AND num_nonnulls(interval_days, month_day, month_week_ordinal, month_week_day) = 0
        WHEN 'MONTHLY' THEN
            num_nonnulls(interval_days, days_of_week) = 0
            AND ((month_day IS NOT NULL AND num_nonnulls(month_week_ordinal, month_week_day) = 0)
              OR (month_day IS NULL AND num_nonnulls(month_week_ordinal, month_week_day) = 2))
        WHEN 'CUSTOM' THEN
            interval_days IS NOT NULL
            AND num_nonnulls(days_of_week, month_day, month_week_ordinal, month_week_day) = 0
    END
);
