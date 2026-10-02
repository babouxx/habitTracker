package com.baboux.perso.habittracker.recurrence;

import java.time.LocalDate;

class DailyStrategy implements RecurrenceStrategy {

    @Override
    public RecurrenceType type() {
        return RecurrenceType.DAILY;
    }

    @Override
    public boolean matches(RecurrenceRule rule, LocalDate date) {
        return true;
    }
}
