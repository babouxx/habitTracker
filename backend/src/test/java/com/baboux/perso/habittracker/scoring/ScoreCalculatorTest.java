package com.baboux.perso.habittracker.scoring;

import com.baboux.perso.habittracker.task.Priority;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static com.baboux.perso.habittracker.task.Priority.HIGH;
import static com.baboux.perso.habittracker.task.Priority.LOW;
import static com.baboux.perso.habittracker.task.Priority.MEDIUM;
import static com.baboux.perso.habittracker.task.Priority.URGENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * Tâche 6.1 — formule de score pondérée (plan §7), en unitaire pur.
 *
 * <pre>
 * score_item = 1 (fait) | 0 (manqué) | fraction de sous-tâches complétées
 * poids_item = priorityWeight(priorité) × categoryWeight(catégorie)
 * global     = Σ(score_item × poids_item) / Σ(poids_item) × 100
 * Σ(poids_item) == 0  →  null (jour neutre), JAMAIS 0
 * </pre>
 *
 * <p>Contrat attendu :
 * <pre>
 * enum task.Priority { LOW, MEDIUM, HIGH, URGENT }
 * record scoring.ScoreItem(double completion, Priority priority, String category)   // completion ∈ [0, 1], category nullable
 * record scoring.ScoringProperties(Map&lt;Priority, Double&gt; priorityWeights, Map&lt;String, Double&gt; categoryWeights)
 *        // @ConfigurationProperties("scoring") ; poids absent de la map → 1.0
 * class  scoring.ScoreCalculator(ScoringProperties properties)
 *        Double globalScore(List&lt;ScoreItem&gt; items)   // null ou valeur dans [0, 100]
 * </pre>
 */
class ScoreCalculatorTest {

    private static final ScoringProperties NEUTRAL_WEIGHTS = new ScoringProperties(Map.of(), Map.of());

    private final ScoreCalculator neutral = new ScoreCalculator(NEUTRAL_WEIGHTS);

    private static ScoreItem done(Priority priority) {
        return new ScoreItem(1.0, priority, null);
    }

    private static ScoreItem missed(Priority priority) {
        return new ScoreItem(0.0, priority, null);
    }

    /** Critère "Fait quand" de la tâche 6.1. */
    @Test
    void dayWithNothingPlannedIsNullNotZero() {
        assertThat(neutral.globalScore(List.of())).isNull();
    }

    @Test
    void dayWhereEverythingWasMissedIsZeroNotNull() {
        assertThat(neutral.globalScore(List.of(missed(MEDIUM), missed(HIGH)))).isNotNull().isEqualTo(0.0);
    }

    @Test
    void everythingDoneIs100() {
        assertThat(neutral.globalScore(List.of(done(LOW), done(URGENT)))).isCloseTo(100.0, within(0.001));
    }

    @Test
    void halfDoneWithEqualWeightsIs50() {
        assertThat(neutral.globalScore(List.of(done(MEDIUM), missed(MEDIUM)))).isCloseTo(50.0, within(0.001));
    }

    @Test
    void subtaskFractionCountsPartially() {
        ScoreItem threeOfFourSubtasks = new ScoreItem(0.75, MEDIUM, null);

        assertThat(neutral.globalScore(List.of(threeOfFourSubtasks))).isCloseTo(75.0, within(0.001));
    }

    @Test
    void priorityWeightsAreApplied() {
        ScoreCalculator calculator = new ScoreCalculator(new ScoringProperties(Map.of(LOW, 1.0, HIGH, 3.0), Map.of()));

        // (1×3 + 0×1) / (3 + 1) = 75 %
        assertThat(calculator.globalScore(List.of(done(HIGH), missed(LOW)))).isCloseTo(75.0, within(0.001));
    }

    @Test
    void categoryWeightsMultiplyPriorityWeights() {
        ScoreCalculator calculator = new ScoreCalculator(new ScoringProperties(
                Map.of(HIGH, 2.0), Map.of("sport", 2.0)));

        ScoreItem sportHighDone = new ScoreItem(1.0, HIGH, "sport");   // poids 2 × 2 = 4
        ScoreItem otherMediumMissed = new ScoreItem(0.0, MEDIUM, "travail"); // poids 1 × 1 = 1

        // 4 / 5 = 80 %
        assertThat(calculator.globalScore(List.of(sportHighDone, otherMediumMissed))).isCloseTo(80.0, within(0.001));
    }

    @Test
    void itemsWithoutCategoryUseDefaultWeight() {
        ScoreCalculator calculator = new ScoreCalculator(new ScoringProperties(Map.of(), Map.of("sport", 3.0)));

        // (1×3 + 0×1) / 4 = 75 %
        assertThat(calculator.globalScore(List.of(new ScoreItem(1.0, MEDIUM, "sport"), new ScoreItem(0.0, MEDIUM, null))))
                .isCloseTo(75.0, within(0.001));
    }

    @Test
    void zeroTotalWeightIsANeutralDay() {
        ScoreCalculator calculator = new ScoreCalculator(new ScoringProperties(Map.of(LOW, 0.0), Map.of()));

        assertThat(calculator.globalScore(List.of(done(LOW), missed(LOW)))).isNull();
    }

    @Test
    void zeroWeightItemsAreIgnoredButOthersStillCount() {
        ScoreCalculator calculator = new ScoreCalculator(new ScoringProperties(Map.of(LOW, 0.0), Map.of()));

        assertThat(calculator.globalScore(List.of(missed(LOW), done(MEDIUM)))).isCloseTo(100.0, within(0.001));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 1.01, Double.NaN})
    void completionMustBeBetween0And1(double completion) {
        assertThatThrownBy(() -> new ScoreItem(completion, MEDIUM, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void negativeWeightsAreRejected() {
        assertThatThrownBy(() -> new ScoringProperties(Map.of(LOW, -1.0), Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scoreIsAlwaysWithin0And100() {
        ScoreCalculator calculator = new ScoreCalculator(new ScoringProperties(Map.of(URGENT, 10.0), Map.of("x", 7.5)));
        List<ScoreItem> items = List.of(
                new ScoreItem(1.0, URGENT, "x"), new ScoreItem(0.3, LOW, null), new ScoreItem(0.9, HIGH, "x"));

        assertThat(calculator.globalScore(items)).isBetween(0.0, 100.0);
    }
}
