package com.baboux.perso.habittracker.recurrence;

import java.time.LocalDate;

/** "Le 31 de chaque mois" : dans un mois plus court, ramené au dernier jour (30 avril, 28/29 février). */
class MonthlyFixedDayStrategy implements RecurrenceStrategy {

    @Override
    public RecurrenceType type() {
        return RecurrenceType.MONTHLY_FIXED_DAY;
    }

    @Override
    public boolean matches(RecurrenceRule rule, LocalDate date) {
        int dayInThisMonth = Math.min(rule.monthDay(), date.lengthOfMonth());
        return date.getDayOfMonth() == dayInThisMonth;
    }
}
