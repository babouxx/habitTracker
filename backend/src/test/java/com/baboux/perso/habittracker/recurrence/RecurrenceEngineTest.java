package com.baboux.perso.habittracker.recurrence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Stream;

import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tâche 1.1 — moteur de récurrence (fonction pure {@code occursOn(rule, date)}).
 *
 * <p>Contrat attendu (package {@code com.baboux.perso.habittracker.recurrence}, aucune dépendance Spring/JPA) :
 * <pre>
 * RecurrenceRule (immuable)
 *   static daily(LocalDate startDate)
 *   static weekly(LocalDate startDate, Set&lt;DayOfWeek&gt; daysOfWeek)
 *   static monthlyOnDay(LocalDate startDate, int dayOfMonth)                      // 1..31
 *   static monthlyOnWeekday(LocalDate startDate, int ordinal, DayOfWeek dayOfWeek) // "le 2e mardi" : ordinal 1..5
 *   static everyNDays(LocalDate startDate, int intervalDays)                      // CUSTOM, ancré sur startDate
 *   withEndDate(LocalDate endDate)          -> nouvelle règle, endDate incluse
 *   withOccurrenceCount(int count)          -> nouvelle règle, s'arrête après `count` occurrences
 *
 * RecurrenceEngine (Strategy : DailyStrategy, WeeklyStrategy, MonthlyFixedDayStrategy,
 *                   MonthlyWeekdayStrategy, CustomIntervalStrategy)
 *   boolean occursOn(RecurrenceRule rule, LocalDate date)
 *   List&lt;LocalDate&gt; occurrencesBetween(RecurrenceRule rule, LocalDate from, LocalDate to) // bornes incluses, triée
 * </pre>
 *
 * <p>Décision "31 → 30" (à valider) : un jour fixe absent du mois est ramené au <b>dernier jour du mois</b>
 * (le 31 tombe le 30 avril, le 28 ou 29 février). À l'inverse, un "5e lundi" absent du mois
 * ne produit <b>aucune</b> occurrence ce mois-là.
 */
class RecurrenceEngineTest {

    private final RecurrenceEngine engine = new RecurrenceEngine();

    private static LocalDate d(String iso) {
        return LocalDate.parse(iso);
    }

    @Nested
    @DisplayName("DAILY")
    class Daily {

        private final RecurrenceRule rule = RecurrenceRule.daily(d("2026-01-01"));

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
                "2026-01-01, true",   // jour de début inclus
                "2026-01-02, true",
                "2026-06-15, true",
                "2027-01-01, true",   // passage d'année
                "2025-12-31, false",  // avant le début
        })
        void occursEveryDayFromStartDate(LocalDate date, boolean expected) {
            assertThat(engine.occursOn(rule, date)).isEqualTo(expected);
        }

        @Test
        void includesFebruary29thOnLeapYear() {
            RecurrenceRule leap = RecurrenceRule.daily(d("2024-02-01"));

            assertThat(engine.occursOn(leap, d("2024-02-29"))).isTrue();
            assertThat(engine.occurrencesBetween(leap, d("2024-02-27"), d("2024-03-01")))
                    .containsExactly(d("2024-02-27"), d("2024-02-28"), d("2024-02-29"), d("2024-03-01"));
        }

        @Test
        void endDateIsInclusive() {
            RecurrenceRule bounded = rule.withEndDate(d("2026-01-10"));

            assertThat(engine.occursOn(bounded, d("2026-01-10"))).isTrue();
            assertThat(engine.occursOn(bounded, d("2026-01-11"))).isFalse();
        }

        @Test
        void stopsAfterOccurrenceCount() {
            RecurrenceRule threeTimes = rule.withOccurrenceCount(3);

            assertThat(engine.occursOn(threeTimes, d("2026-01-03"))).isTrue();
            assertThat(engine.occursOn(threeTimes, d("2026-01-04"))).isFalse();
            assertThat(engine.occurrencesBetween(threeTimes, d("2026-01-01"), d("2026-01-31"))).hasSize(3);
        }
    }

    @Nested
    @DisplayName("WEEKLY")
    class Weekly {

        // 2026-01-01 est un jeudi
        private final RecurrenceRule mondayAndWednesday = RecurrenceRule.weekly(d("2026-01-01"), Set.of(MONDAY, WEDNESDAY));

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
                "2026-01-05, true",   // lundi
                "2026-01-07, true",   // mercredi
                "2026-01-06, false",  // mardi
                "2026-01-01, false",  // jeudi = startDate, mais pas un jour sélectionné
                "2026-01-11, false",  // dimanche
                "2025-12-29, false",  // lundi, mais avant startDate
                "2025-12-31, false",  // mercredi, mais avant startDate
        })
        void occursOnlyOnSelectedDays(LocalDate date, boolean expected) {
            assertThat(engine.occursOn(mondayAndWednesday, date)).isEqualTo(expected);
        }

        @Test
        void occurrenceCountCountsMatchingDaysOnly() {
            RecurrenceRule threeTimes = mondayAndWednesday.withOccurrenceCount(3);

            assertThat(engine.occurrencesBetween(threeTimes, d("2026-01-01"), d("2026-01-31")))
                    .containsExactly(d("2026-01-05"), d("2026-01-07"), d("2026-01-12"));
        }
    }

    @Nested
    @DisplayName("MONTHLY — jour fixe")
    class MonthlyFixedDay {

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
                "2026-01-15, true",
                "2026-02-15, true",
                "2026-12-15, true",
                "2026-01-14, false",
                "2026-01-16, false",
        })
        void occursOnSameDayEachMonth(LocalDate date, boolean expected) {
            RecurrenceRule the15th = RecurrenceRule.monthlyOnDay(d("2026-01-01"), 15);

            assertThat(engine.occursOn(the15th, date)).isEqualTo(expected);
        }

        @ParameterizedTest(name = "le 31 : {0} -> {1}")
        @CsvSource({
                "2026-01-31, true",   // mois de 31 jours : le 31 lui-même
                "2026-01-30, false",
                "2026-04-30, true",   // avril a 30 jours : ramené au 30
                "2026-04-29, false",
                "2026-05-31, true",
                "2026-05-30, false",  // mai a 31 jours : surtout pas le 30
                "2026-02-28, true",   // février non bissextile
                "2026-02-27, false",
        })
        void day31FallsBackToLastDayOfShorterMonths(LocalDate date, boolean expected) {
            RecurrenceRule the31st = RecurrenceRule.monthlyOnDay(d("2026-01-01"), 31);

            assertThat(engine.occursOn(the31st, date)).isEqualTo(expected);
        }

        @ParameterizedTest(name = "le 29 : {0} -> {1}")
        @CsvSource({
                "2024-02-29, true",   // bissextile : le 29 existe
                "2024-02-28, false",
                "2025-02-28, true",   // non bissextile : ramené au 28
                "2025-03-29, true",
                "2025-03-28, false",
        })
        void day29AndLeapYears(LocalDate date, boolean expected) {
            RecurrenceRule the29th = RecurrenceRule.monthlyOnDay(d("2024-01-01"), 29);

            assertThat(engine.occursOn(the29th, date)).isEqualTo(expected);
        }

        @Test
        void exactlyOneOccurrencePerMonth() {
            RecurrenceRule the31st = RecurrenceRule.monthlyOnDay(d("2026-01-01"), 31);

            assertThat(engine.occurrencesBetween(the31st, d("2026-01-01"), d("2026-12-31"))).hasSize(12);
        }
    }

    @Nested
    @DisplayName("MONTHLY — Ne jour de semaine")
    class MonthlyWeekday {

        @ParameterizedTest(name = "2e mardi : {0} -> {1}")
        @CsvSource({
                "2026-01-13, true",
                "2026-02-10, true",
                "2026-01-06, false",  // 1er mardi
                "2026-01-20, false",  // 3e mardi
                "2026-01-12, false",  // lundi de la bonne semaine
        })
        void secondTuesday(LocalDate date, boolean expected) {
            RecurrenceRule rule = RecurrenceRule.monthlyOnWeekday(d("2026-01-01"), 2, TUESDAY);

            assertThat(engine.occursOn(rule, date)).isEqualTo(expected);
        }

        @Test
        void fifthMondaySkipsMonthsThatDoNotHaveOne() {
            RecurrenceRule fifthMonday = RecurrenceRule.monthlyOnWeekday(d("2026-01-01"), 5, MONDAY);

            // Janvier, février, avril et mai 2026 n'ont que 4 lundis : aucune occurrence ces mois-là.
            assertThat(engine.occurrencesBetween(fifthMonday, d("2026-01-01"), d("2026-06-30")))
                    .containsExactly(d("2026-03-30"), d("2026-06-29"));
        }

        @Test
        void fifthMondayIsNeitherTheFourthNorTheFirstOfNextMonth() {
            RecurrenceRule fifthMonday = RecurrenceRule.monthlyOnWeekday(d("2026-01-01"), 5, MONDAY);

            assertThat(engine.occursOn(fifthMonday, d("2026-01-26"))).as("4e lundi de janvier").isFalse();
            assertThat(engine.occursOn(fifthMonday, d("2026-02-02"))).as("1er lundi de février").isFalse();
        }
    }

    @Nested
    @DisplayName("CUSTOM — tous les N jours")
    class CustomInterval {

        @ParameterizedTest(name = "tous les 3 jours : {0} -> {1}")
        @CsvSource({
                "2026-01-01, true",
                "2026-01-04, true",
                "2026-01-07, true",
                "2026-01-02, false",
                "2026-01-05, false",
                "2026-12-30, true",   // 363 jours après le début
                "2026-12-31, false",
                "2027-01-02, true",   // 366 jours après le début, au-delà du changement d'année
                "2025-12-29, false",  // "multiple de 3" mais avant le début
        })
        void everyThreeDays(LocalDate date, boolean expected) {
            RecurrenceRule rule = RecurrenceRule.everyNDays(d("2026-01-01"), 3);

            assertThat(engine.occursOn(rule, date)).isEqualTo(expected);
        }

        @Test
        void countsFebruary29thAsARealDay() {
            RecurrenceRule everyTwoDays = RecurrenceRule.everyNDays(d("2024-02-27"), 2);

            assertThat(engine.occurrencesBetween(everyTwoDays, d("2024-02-27"), d("2024-03-04")))
                    .containsExactly(d("2024-02-27"), d("2024-02-29"), d("2024-03-02"), d("2024-03-04"));
        }
    }

    /**
     * Règle de non-report (cahier §3) : une occurrence ratée n'est jamais décalée.
     * Le moteur est une fonction pure de (règle, date) — il ne connaît pas l'historique —
     * donc aucune date "suivante" ne peut devenir une occurrence par rattrapage.
     */
    @Nested
    @DisplayName("Non-report")
    class NoCarryOver {

        @Test
        void weeklyOccurrenceIsNotMovedToTheNextDay() {
            RecurrenceRule mondays = RecurrenceRule.weekly(d("2026-01-01"), Set.of(MONDAY));

            assertThat(engine.occursOn(mondays, d("2026-01-06"))).as("mardi après un lundi").isFalse();
            assertThat(engine.occurrencesBetween(mondays, d("2026-01-05"), d("2026-01-11")))
                    .containsExactly(d("2026-01-05"));
        }

        @Test
        void intervalStaysAnchoredOnStartDateNotOnLastOccurrence() {
            RecurrenceRule everyThreeDays = RecurrenceRule.everyNDays(d("2026-01-01"), 3);

            // Même si l'occurrence du 04 n'a pas été faite, la suivante reste le 07 (pas le 05 ni le 08).
            assertThat(engine.occurrencesBetween(everyThreeDays, d("2026-01-05"), d("2026-01-10")))
                    .containsExactly(d("2026-01-07"), d("2026-01-10"));
        }

        @Test
        void missingMonthlyWeekdayIsNotPushedToNextMonth() {
            RecurrenceRule fifthMonday = RecurrenceRule.monthlyOnWeekday(d("2026-01-01"), 5, MONDAY);

            assertThat(engine.occurrencesBetween(fifthMonday, d("2026-02-01"), d("2026-03-29"))).isEmpty();
        }
    }

    @Nested
    @DisplayName("occurrencesBetween")
    class Between {

        private final RecurrenceRule daily = RecurrenceRule.daily(d("2026-01-01"));

        @Test
        void boundsAreInclusive() {
            assertThat(engine.occurrencesBetween(daily, d("2026-01-10"), d("2026-01-12")))
                    .containsExactly(d("2026-01-10"), d("2026-01-11"), d("2026-01-12"));
        }

        @Test
        void singleDayRange() {
            assertThat(engine.occurrencesBetween(daily, d("2026-01-10"), d("2026-01-10")))
                    .containsExactly(d("2026-01-10"));
        }

        @Test
        void invertedRangeIsEmpty() {
            assertThat(engine.occurrencesBetween(daily, d("2026-01-12"), d("2026-01-10"))).isEmpty();
        }

        @Test
        void rangeEntirelyBeforeStartIsEmpty() {
            assertThat(engine.occurrencesBetween(daily, d("2025-01-01"), d("2025-12-31"))).isEmpty();
        }

        @Test
        void isConsistentWithOccursOn() {
            RecurrenceRule rule = RecurrenceRule.monthlyOnWeekday(d("2026-01-01"), 2, TUESDAY);
            LocalDate from = d("2026-01-01");
            LocalDate to = d("2026-12-31");

            var expected = from.datesUntil(to.plusDays(1)).filter(date -> engine.occursOn(rule, date)).toList();

            assertThat(engine.occurrencesBetween(rule, from, to)).containsExactlyElementsOf(expected);
        }
    }

    static Stream<Arguments> everyRuleType() {
        LocalDate start = d("2026-03-10");
        return Stream.of(
                Arguments.of("DAILY", RecurrenceRule.daily(start)),
                Arguments.of("WEEKLY", RecurrenceRule.weekly(start, Set.of(DayOfWeek.values()))),
                Arguments.of("MONTHLY jour fixe", RecurrenceRule.monthlyOnDay(start, 5)),
                Arguments.of("MONTHLY Ne jour", RecurrenceRule.monthlyOnWeekday(start, 1, MONDAY)),
                Arguments.of("CUSTOM", RecurrenceRule.everyNDays(start, 1)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("everyRuleType")
    void noRuleTypeOccursBeforeItsStartDate(String label, RecurrenceRule rule) {
        assertThat(engine.occurrencesBetween(rule, d("2026-01-01"), d("2026-03-09"))).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("everyRuleType")
    void noRuleTypeOccursAfterItsEndDate(String label, RecurrenceRule rule) {
        RecurrenceRule bounded = rule.withEndDate(d("2026-06-30"));

        assertThat(engine.occurrencesBetween(bounded, d("2026-07-01"), d("2026-12-31"))).isEmpty();
        assertThat(engine.occurrencesBetween(bounded, d("2026-03-10"), d("2026-06-30"))).isNotEmpty();
    }
}
