package com.baboux.perso.habittracker.recurrence;

import java.time.LocalDate;

/**
 * Motif propre à un type de règle. Les bornes communes (startDate, endDate, occurrenceCount)
 * sont appliquées une seule fois par {@link RecurrenceEngine}, jamais dans les stratégies.
 */
interface RecurrenceStrategy {

    RecurrenceType type();

    /** Appelé uniquement avec {@code date >= rule.startDate()}. */
    boolean matches(RecurrenceRule rule, LocalDate date);
}
