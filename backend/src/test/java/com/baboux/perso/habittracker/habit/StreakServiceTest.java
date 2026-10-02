package com.baboux.perso.habittracker.habit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.baboux.perso.habittracker.habit.DayOutcome.DONE;
import static com.baboux.perso.habittracker.habit.DayOutcome.MISSED;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tâche 4.2 — machine à états streak / gel (plan §7, cahier §4.6), testée en unitaire pur.
 *
 * <p>Contrat attendu (package {@code com.baboux.perso.habittracker.habit}, aucune dépendance Spring) :
 * <pre>
 * enum DayOutcome { DONE, MISSED }
 * record StreakState(int currentStreak, int bestStreak, int freezeStock, int daysSinceLastFreeze) {
 *     static StreakState initial()   // tout à 0
 * }
 * StreakService
 *   StreakState next(StreakState state, DayOutcome outcome)
 *   StreakState recomputeFromHistory(List&lt;DayOutcome&gt; days)   // rejoue depuis initial(), jour par jour
 * </pre>
 *
 * <p>Règles :
 * <ul>
 *   <li>DONE : streak +1, record = max(record, streak), compteur de gel +1 ; à 6 → +1 gel (plafond 2) et compteur à 0.</li>
 *   <li>MISSED avec stock &gt; 0 : un gel est consommé, le streak est préservé (ni +1, ni cassé), compteur inchangé.</li>
 *   <li>MISSED avec stock = 0 : streak à 0, compteur à 0, record conservé.</li>
 * </ul>
 */
class StreakServiceTest {

    private final StreakService service = new StreakService();

    private static List<DayOutcome> days(Object... groups) {
        // days(6, DONE, 1, MISSED) -> 6 x DONE puis 1 x MISSED
        List<DayOutcome> result = new ArrayList<>();
        for (int i = 0; i < groups.length; i += 2) {
            result.addAll(Collections.nCopies((Integer) groups[i], (DayOutcome) groups[i + 1]));
        }
        return result;
    }

    private StreakState replay(Object... groups) {
        return service.recomputeFromHistory(days(groups));
    }

    @Test
    void initialStateIsEmpty() {
        assertThat(StreakState.initial()).isEqualTo(new StreakState(0, 0, 0, 0));
    }

    @Test
    void emptyHistoryGivesInitialState() {
        assertThat(service.recomputeFromHistory(List.of())).isEqualTo(StreakState.initial());
    }

    @Nested
    @DisplayName("Jours réussis")
    class DoneDays {

        @Test
        void eachDoneDayExtendsTheStreakAndTheRecord() {
            assertThat(replay(3, DONE)).isEqualTo(new StreakState(3, 3, 0, 3));
        }

        @Test
        void noFreezeBeforeDay6() {
            assertThat(replay(5, DONE).freezeStock()).isZero();
        }

        @Test
        void freezeIsEarnedExactlyOnDay6AndCounterRestarts() {
            assertThat(replay(6, DONE)).isEqualTo(new StreakState(6, 6, 1, 0));
        }

        @Test
        void secondFreezeOnDay12() {
            assertThat(replay(11, DONE).freezeStock()).isEqualTo(1);
            assertThat(replay(12, DONE)).isEqualTo(new StreakState(12, 12, 2, 0));
        }

        @Test
        void freezeStockIsCappedAt2() {
            assertThat(replay(18, DONE)).isEqualTo(new StreakState(18, 18, 2, 0));
            assertThat(replay(60, DONE).freezeStock()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("Jour manqué avec gel disponible")
    class MissedWithFreeze {

        @Test
        void consumesOneFreezeAndPreservesTheStreak() {
            StreakState afterSix = replay(6, DONE);

            StreakState afterMiss = service.next(afterSix, MISSED);

            assertThat(afterMiss).isEqualTo(new StreakState(6, 6, 0, 0));
        }

        @Test
        void streakContinuesAfterAFrozenDay() {
            assertThat(replay(6, DONE, 1, MISSED, 2, DONE)).isEqualTo(new StreakState(8, 8, 0, 2));
        }

        @Test
        void twoFreezesAbsorbTwoMissedDays() {
            assertThat(replay(12, DONE, 2, MISSED)).isEqualTo(new StreakState(12, 12, 0, 0));
        }

        @Test
        void freezeCounterIsNotResetByAFrozenDay() {
            // 8 DONE : gel gagné au 6e, compteur à 2 ; le jour gelé ne remet pas le compteur à 0
            StreakState state = replay(8, DONE, 1, MISSED);
            assertThat(state.daysSinceLastFreeze()).isEqualTo(2);

            // ... donc 4 jours réussis de plus suffisent pour le prochain gel
            assertThat(service.recomputeFromHistory(days(8, DONE, 1, MISSED, 4, DONE)).freezeStock()).isEqualTo(1);
        }

        /**
         * Piège classique (plan §7) : un gel consommé ne doit pas "réapparaître" au jour réussi suivant
         * sous prétexte que le streak courant (6, puis 7) est toujours ≥ 6.
         */
        @Test
        void consumedFreezeDoesNotReappear() {
            assertThat(replay(6, DONE, 1, MISSED, 1, DONE).freezeStock()).isZero();
            assertThat(replay(6, DONE, 1, MISSED, 5, DONE).freezeStock()).isZero();
            assertThat(replay(6, DONE, 1, MISSED, 6, DONE).freezeStock()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Jour manqué sans gel")
    class MissedWithoutFreeze {

        /** Cas limite obligatoire : gel à stock 0 → pas de stock négatif, le streak casse. */
        @Test
        void missWithEmptyStockBreaksTheStreak() {
            StreakState afterFive = replay(5, DONE);

            StreakState afterMiss = service.next(afterFive, MISSED);

            assertThat(afterMiss).isEqualTo(new StreakState(0, 5, 0, 0));
        }

        @Test
        void missOnInitialStateStaysAtZero() {
            assertThat(service.next(StreakState.initial(), MISSED)).isEqualTo(StreakState.initial());
        }

        @Test
        void lastFreezeThenAnotherMissBreaksTheStreak() {
            assertThat(replay(6, DONE, 2, MISSED)).isEqualTo(new StreakState(0, 6, 0, 0));
        }

        /** Cas limite obligatoire : le record survit à la rupture. */
        @Test
        void bestStreakIsPreservedAfterABreak() {
            StreakState state = replay(10, DONE, 3, MISSED, 4, DONE);

            assertThat(state.currentStreak()).isEqualTo(4);
            assertThat(state.bestStreak()).isEqualTo(10);
        }

        @Test
        void bestStreakIsBeatenOnlyWhenTheNewStreakExceedsIt() {
            assertThat(replay(3, DONE, 1, MISSED, 3, DONE).bestStreak()).isEqualTo(3);
            assertThat(replay(3, DONE, 1, MISSED, 4, DONE).bestStreak()).isEqualTo(4);
        }

        @Test
        void breakResetsTheFreezeCounter() {
            // 5 jours réussis puis rupture : les 5 jours ne comptent plus pour le prochain gel
            assertThat(replay(5, DONE, 1, MISSED, 1, DONE).freezeStock()).isZero();
            assertThat(replay(5, DONE, 1, MISSED, 5, DONE).freezeStock()).isZero();
            assertThat(replay(5, DONE, 1, MISSED, 6, DONE).freezeStock()).isEqualTo(1);
        }

        @Test
        void earnedFreezesAreKeptAfterAFreezeIsUsedAndStreakLaterBreaks() {
            // 12 DONE (2 gels) -> 3 MISSED : 2 gels consommés puis rupture
            assertThat(replay(12, DONE, 3, MISSED)).isEqualTo(new StreakState(0, 12, 0, 0));
        }
    }

    @Nested
    @DisplayName("Incrémental vs recalcul complet")
    class IncrementalVsRecompute {

        /** L'écriture du jour même (next) et le backfill (recomputeFromHistory) doivent toujours tomber d'accord. */
        @Test
        void incrementalUpdatesMatchFullRecompute() {
            List<DayOutcome> history = days(7, DONE, 1, MISSED, 2, DONE, 1, MISSED, 1, MISSED, 9, DONE, 1, MISSED, 13, DONE);

            StreakState incremental = StreakState.initial();
            for (DayOutcome day : history) {
                incremental = service.next(incremental, day);
            }

            assertThat(service.recomputeFromHistory(history)).isEqualTo(incremental);
        }

        @Test
        void nextIsPureAndDoesNotMutateItsInput() {
            StreakState before = replay(4, DONE);
            StreakState copy = new StreakState(before.currentStreak(), before.bestStreak(), before.freezeStock(), before.daysSinceLastFreeze());

            service.next(before, DONE);
            service.next(before, MISSED);

            assertThat(before).isEqualTo(copy);
        }
    }
}
