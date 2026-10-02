package com.baboux.perso.habittracker.recurrence;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** "Tous les N jours", toujours ancré sur startDate (jamais sur la dernière occurrence faite : non-report). */
class CustomIntervalStrategy implements RecurrenceStrategy {

    @Override
    public RecurrenceType type() {
        return RecurrenceType.CUSTOM;
    }

    @Override
    public boolean matches(RecurrenceRule rule, LocalDate date) {
        return ChronoUnit.DAYS.between(rule.startDate(), date) % rule.intervalDays() == 0;
    }
}
