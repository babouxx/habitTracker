package com.baboux.perso.habittracker.habit;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Rejeu pur de l'historique d'une habitude en une liste de {@link DayOutcome}, jour par jour.
 * Les jours neutres (non prévus, sautés, archivés sans réussite) ne produisent aucune entrée.
 */
final class StreakReplay {

    record Input(LocalDate today, Map<LocalDate, HabitEntryStatus> statuses,
                 Predicate<LocalDate> due, Predicate<LocalDate> archived,
                 boolean passesWithoutEntry, Integer timesPerWeek) {}

    private StreakReplay() {}

    static List<DayOutcome> outcomes(Input input) {
        Map<LocalDate, HabitEntryStatus> statuses = input.statuses();
        if (statuses.isEmpty()) {
            return List.of();
        }
        LocalDate first = Collections.min(statuses.keySet());
        boolean weekly = input.timesPerWeek() != null;
        List<DayOutcome> result = new ArrayList<>();

        // La première semaine n'est pénalisée que si la première saisie tombe un lundi
        boolean weekPenalizable = first.getDayOfWeek() == DayOfWeek.MONDAY;
        int weekSuccesses = 0;

        for (LocalDate day = first; !day.isAfter(input.today()); day = day.plusDays(1)) {
            boolean past = day.isBefore(input.today());
            boolean archived = input.archived().test(day);
            HabitEntryStatus status = statuses.get(day);

            if (status == HabitEntryStatus.DONE) {
                result.add(DayOutcome.DONE);
                weekSuccesses++;
            } else if (archived || status == HabitEntryStatus.SKIPPED) {
                // neutre
            } else if (past && input.passesWithoutEntry() && status == null
                    && (weekly || input.due().test(day))) {
                result.add(DayOutcome.DONE);
                weekSuccesses++;
            } else if (!weekly && past && input.due().test(day)) {
                result.add(DayOutcome.MISSED);
            }

            if (archived) {
                weekPenalizable = false;
            }
            if (weekly && past && day.getDayOfWeek() == DayOfWeek.SUNDAY) {
                if (weekPenalizable && weekSuccesses < input.timesPerWeek()) {
                    result.add(DayOutcome.MISSED);
                }
                weekPenalizable = true;
                weekSuccesses = 0;
            }
        }
        return result;
    }
}
