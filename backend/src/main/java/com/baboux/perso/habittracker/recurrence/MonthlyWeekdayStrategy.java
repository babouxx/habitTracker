package com.baboux.perso.habittracker.recurrence;

import java.time.LocalDate;

/** "Le 2e mardi du mois". Un "5e lundi" absent du mois ne produit aucune occurrence (jamais reporté). */
class MonthlyWeekdayStrategy implements RecurrenceStrategy {

    @Override
    public RecurrenceType type() {
        return RecurrenceType.MONTHLY_WEEKDAY;
    }

    @Override
    public boolean matches(RecurrenceRule rule, LocalDate date) {
        int ordinalInMonth = (date.getDayOfMonth() - 1) / 7 + 1; // jours 1-7 -> 1er, 8-14 -> 2e, ..., 29-31 -> 5e
        return date.getDayOfWeek() == rule.monthWeekDay() && ordinalInMonth == rule.monthWeekOrdinal();
    }
}
