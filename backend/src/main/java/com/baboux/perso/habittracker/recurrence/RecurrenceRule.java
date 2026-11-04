package com.baboux.perso.habittracker.recurrence;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Règle de récurrence immuable, sans aucune dépendance Spring/JPA (la persistance est gérée à part,
 * cf. {@code habit.RecurrenceRuleEntity}). Une règle invalide est refusée dès sa construction :
 * le moteur n'a jamais à "tolérer" une règle incohérente.
 *
 * <p>Seuls les champs propres au {@link #type()} sont renseignés, les autres valent {@code null}.
 */
public record RecurrenceRule(
        RecurrenceType type,
        LocalDate startDate,
        LocalDate endDate,              // incluse, nullable
        Integer occurrenceCount,        // s'arrête après N occurrences, nullable
        Set<DayOfWeek> daysOfWeek,      // WEEKLY
        Integer monthDay,               // MONTHLY_FIXED_DAY (1..31, ramené au dernier jour des mois plus courts)
        Integer monthWeekOrdinal,       // MONTHLY_WEEKDAY (1..5)
        DayOfWeek monthWeekDay,         // MONTHLY_WEEKDAY
        Integer intervalDays            // CUSTOM (> 0, ancré sur startDate)
) {

    public RecurrenceRule {
        Objects.requireNonNull(type, "type obligatoire");
        Objects.requireNonNull(startDate, "startDate obligatoire");
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("endDate (" + endDate + ") avant startDate (" + startDate + ")");
        }
        if (occurrenceCount != null && occurrenceCount <= 0) {
            throw new IllegalArgumentException("occurrenceCount doit être > 0 : " + occurrenceCount);
        }
        switch (type) {
            case DAILY -> { }
            case WEEKLY -> {
                if (daysOfWeek == null || daysOfWeek.isEmpty()) {
                    throw new IllegalArgumentException("une règle WEEKLY a besoin d'au moins un jour");
                }
                daysOfWeek = Set.copyOf(EnumSet.copyOf(daysOfWeek));
            }
            case MONTHLY_FIXED_DAY -> requireBetween("monthDay", monthDay, 1, 31);
            case MONTHLY_WEEKDAY -> {
                requireBetween("monthWeekOrdinal", monthWeekOrdinal, 1, 5);
                Objects.requireNonNull(monthWeekDay, "monthWeekDay obligatoire");
            }
            case CUSTOM -> {
                if (intervalDays == null || intervalDays <= 0) {
                    throw new IllegalArgumentException("intervalDays doit être > 0 : " + intervalDays);
                }
            }
        }
    }

    public static RecurrenceRule daily(LocalDate startDate) {
        return new RecurrenceRule(RecurrenceType.DAILY, startDate, null, null, null, null, null, null, null);
    }

    public static RecurrenceRule weekly(LocalDate startDate, Set<DayOfWeek> daysOfWeek) {
        return new RecurrenceRule(RecurrenceType.WEEKLY, startDate, null, null, daysOfWeek, null, null, null, null);
    }

    public static RecurrenceRule monthlyOnDay(LocalDate startDate, int dayOfMonth) {
        return new RecurrenceRule(RecurrenceType.MONTHLY_FIXED_DAY, startDate, null, null, null, dayOfMonth, null, null, null);
    }

    public static RecurrenceRule monthlyOnWeekday(LocalDate startDate, int ordinal, DayOfWeek dayOfWeek) {
        return new RecurrenceRule(RecurrenceType.MONTHLY_WEEKDAY, startDate, null, null, null, null, ordinal, dayOfWeek, null);
    }

    public static RecurrenceRule everyNDays(LocalDate startDate, int intervalDays) {
        return new RecurrenceRule(RecurrenceType.CUSTOM, startDate, null, null, null, null, null, null, intervalDays);
    }

    public RecurrenceRule withEndDate(LocalDate newEndDate) {
        return new RecurrenceRule(type, startDate, newEndDate, occurrenceCount, daysOfWeek, monthDay,
                monthWeekOrdinal, monthWeekDay, intervalDays);
    }

    public RecurrenceRule withOccurrenceCount(int count) {
        return new RecurrenceRule(type, startDate, endDate, count, daysOfWeek, monthDay,
                monthWeekOrdinal, monthWeekDay, intervalDays);
    }

    private static void requireBetween(String field, Integer value, int min, int max) {
        if (value == null || value < min || value > max) {
            throw new IllegalArgumentException(field + " doit être entre " + min + " et " + max + " : " + value);
        }
    }
}
