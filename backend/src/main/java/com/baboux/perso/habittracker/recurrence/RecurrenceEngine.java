package com.baboux.perso.habittracker.recurrence;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Fonction pure (règle, date) -> occurrence ou non. Ne connaît pas l'historique : une occurrence ratée
 * ne peut donc jamais "glisser" sur une autre date (règle de non-report, cahier §3).
 */
public class RecurrenceEngine {

    private final Map<RecurrenceType, RecurrenceStrategy> strategies = new EnumMap<>(RecurrenceType.class);

    public RecurrenceEngine() {
        Stream.of(new DailyStrategy(), new WeeklyStrategy(), new MonthlyFixedDayStrategy(),
                        new MonthlyWeekdayStrategy(), new CustomIntervalStrategy())
                .forEach(strategy -> strategies.put(strategy.type(), strategy));
        if (strategies.size() != RecurrenceType.values().length) {
            throw new IllegalStateException("chaque RecurrenceType doit avoir sa stratégie");
        }
    }

    public boolean occursOn(RecurrenceRule rule, LocalDate date) {
        if (!withinBounds(rule, date) || !matchesPattern(rule, date)) {
            return false;
        }
        return rule.occurrenceCount() == null || countOccurrencesUpTo(rule, date) <= rule.occurrenceCount();
    }

    /** Occurrences de [from, to], bornes incluses, triées. Vide si from > to. */
    public List<LocalDate> occurrencesBetween(RecurrenceRule rule, LocalDate from, LocalDate to) {
        LocalDate last = rule.endDate() != null && rule.endDate().isBefore(to) ? rule.endDate() : to;
        // Avec un nombre max d'occurrences, il faut compter depuis le début de la règle, pas depuis `from`.
        LocalDate first = rule.occurrenceCount() != null || from.isBefore(rule.startDate()) ? rule.startDate() : from;

        List<LocalDate> result = new ArrayList<>();
        int seen = 0;
        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
            if (!matchesPattern(rule, date)) {
                continue;
            }
            seen++;
            if (rule.occurrenceCount() != null && seen > rule.occurrenceCount()) {
                break;
            }
            if (!date.isBefore(from)) {
                result.add(date);
            }
        }
        return result;
    }

    private boolean withinBounds(RecurrenceRule rule, LocalDate date) {
        return !date.isBefore(rule.startDate()) && (rule.endDate() == null || !date.isAfter(rule.endDate()));
    }

    private boolean matchesPattern(RecurrenceRule rule, LocalDate date) {
        return strategies.get(rule.type()).matches(rule, date);
    }

    private int countOccurrencesUpTo(RecurrenceRule rule, LocalDate date) {
        int count = 0;
        for (LocalDate d = rule.startDate(); !d.isAfter(date); d = d.plusDays(1)) {
            if (matchesPattern(rule, d)) {
                count++;
            }
        }
        return count;
    }
}
