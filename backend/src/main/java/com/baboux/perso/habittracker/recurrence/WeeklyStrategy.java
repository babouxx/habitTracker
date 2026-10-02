package com.baboux.perso.habittracker.recurrence;

import java.time.LocalDate;

class WeeklyStrategy implements RecurrenceStrategy {

    @Override
    public RecurrenceType type() {
        return RecurrenceType.WEEKLY;
    }

    @Override
    public boolean matches(RecurrenceRule rule, LocalDate date) {
        return rule.daysOfWeek().contains(date.getDayOfWeek());
    }
}
