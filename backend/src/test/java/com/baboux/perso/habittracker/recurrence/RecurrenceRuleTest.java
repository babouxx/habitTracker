package com.baboux.perso.habittracker.recurrence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static java.time.DayOfWeek.MONDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tâche 1.1 — invariants de {@link RecurrenceRule} et pureté du package {@code recurrence}.
 * Une règle invalide doit être refusée dès sa construction, jamais "tolérée" par le moteur.
 */
class RecurrenceRuleTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);

    @Test
    void startDateIsMandatory() {
        assertThatThrownBy(() -> RecurrenceRule.daily(null))
                .isInstanceOfAny(IllegalArgumentException.class, NullPointerException.class);
    }

    @Test
    void weeklyRuleNeedsAtLeastOneDay() {
        assertThatThrownBy(() -> RecurrenceRule.weekly(START, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 32})
    void monthlyDayMustBeBetween1And31(int day) {
        assertThatThrownBy(() -> RecurrenceRule.monthlyOnDay(START, day))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 6})
    void monthlyWeekdayOrdinalMustBeBetween1And5(int ordinal) {
        assertThatThrownBy(() -> RecurrenceRule.monthlyOnWeekday(START, ordinal, MONDAY))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -3})
    void intervalMustBeStrictlyPositive(int interval) {
        assertThatThrownBy(() -> RecurrenceRule.everyNDays(START, interval))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void endDateCannotBeBeforeStartDate() {
        assertThatThrownBy(() -> RecurrenceRule.daily(START).withEndDate(START.minusDays(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void occurrenceCountMustBeStrictlyPositive(int count) {
        assertThatThrownBy(() -> RecurrenceRule.daily(START).withOccurrenceCount(count))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rulesAreImmutable() {
        RecurrenceRule original = RecurrenceRule.daily(START);
        RecurrenceRule bounded = original.withEndDate(START.plusDays(5));

        assertThat(bounded).isNotSameAs(original);
        assertThat(new RecurrenceEngine().occursOn(original, START.plusDays(30)))
                .as("la règle d'origine ne doit pas avoir été modifiée").isTrue();
    }

    /** "Aucune dépendance Spring/JPA" : le moteur doit rester testable et réutilisable sans conteneur. */
    @Test
    void recurrencePackageHasNoSpringNorJpaDependency() throws IOException {
        Path packageDir = Path.of("src/main/java/com/baboux/perso/habittracker/recurrence");
        assertThat(packageDir).isDirectory();

        List<String> forbidden = List.of("import org.springframework", "import jakarta.persistence", "import org.hibernate");
        try (Stream<Path> files = Files.walk(packageDir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                for (String prefix : forbidden) {
                    assertThat(source).as("%s ne doit pas contenir '%s'", file.getFileName(), prefix)
                            .doesNotContain(prefix);
                }
            }
        }
    }
}
