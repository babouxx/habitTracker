package com.baboux.perso.habittracker.recurrence;

/**
 * Forme d'une règle côté domaine. Plus fine que l'enum SQL {@code recurrence_type}
 * (DAILY, WEEKLY, MONTHLY, CUSTOM) : "MONTHLY" s'y décline en jour fixe ou en "Ne jour de semaine",
 * ce qui correspond à deux stratégies distinctes.
 */
public enum RecurrenceType {
    DAILY,
    WEEKLY,
    MONTHLY_FIXED_DAY,
    MONTHLY_WEEKDAY,
    CUSTOM
}
