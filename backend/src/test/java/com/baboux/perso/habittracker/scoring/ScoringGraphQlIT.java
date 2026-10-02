package com.baboux.perso.habittracker.scoring;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.AuthSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport.Response;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.baboux.perso.habittracker.support.FixedClockConfig.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Tâche 6.1 — queries GraphQL {@code dailyScore} / {@code heatmap} (plan §5 et §7).
 *
 * <pre>
 * type DailyScore  { date: Date!  globalScore: Float }        # globalScore null = jour neutre
 * type HeatmapDay  { date: Date!  globalScore: Float }
 * type Query { dailyScore(date: Date!): DailyScore   heatmap(year: Int!): [HeatmapDay!]! }
 * </pre>
 *
 * <p>Le score ne lit que des lignes matérialisées (plan §6) : ici, on les insère en SQL. Les jours passés
 * sont lus depuis {@code daily_score} (clos par le batch), le jour courant est calculé à la volée.
 */
@IntegrationTest
class ScoringGraphQlIT extends AbstractPostgresIT {

    private static final String DAILY_SCORE = "query($date: Date!) { dailyScore(date: $date) { date globalScore } }";
    private static final String HEATMAP = "query($year: Int!) { heatmap(year: $year) { date globalScore } }";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    TestDatabase db;
    GraphQlSupport graphQl;
    String token;
    long userId;

    @BeforeEach
    void setUp() throws Exception {
        db = new TestDatabase(jdbc);
        db.truncateAll();
        graphQl = new GraphQlSupport(mvc);
        token = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "score@test.dev"));
        userId = jdbc.queryForObject("SELECT id FROM app_user WHERE email = 'score@test.dev'", Long.class);
    }

    private Double globalScoreOf(Response response) {
        if (response.<Object>path("$.data.dailyScore") == null) {
            return null;
        }
        Number score = response.path("$.data.dailyScore.globalScore");
        return score == null ? null : score.doubleValue();
    }

    /** Critère "Fait quand" de la tâche 6.1 : un jour sans rien de prévu renvoie null, pas 0. */
    @Test
    void dayWithNothingPlannedIsNull() throws Exception {
        Response response = graphQl.execute(DAILY_SCORE, Map.of("date", TODAY.toString()), token).assertNoErrors();

        assertThat(globalScoreOf(response)).isNull();
    }

    @Test
    void todayIsComputedFromMaterializedOccurrences() throws Exception {
        long rule = db.insertDailyRule(userId, TODAY.minusDays(10));
        long sport = db.insertTask(userId, "Sport", rule);
        long lecture = db.insertTask(userId, "Lecture", rule);
        db.insertOccurrence(sport, userId, rule, TODAY, "DONE");
        db.insertOccurrence(lecture, userId, rule, TODAY, "PENDING");

        Response response = graphQl.execute(DAILY_SCORE, Map.of("date", TODAY.toString()), token).assertNoErrors();

        assertThat(globalScoreOf(response)).isCloseTo(50.0, within(0.01));
    }

    @Test
    void allMissedDayIsZeroNotNull() throws Exception {
        long rule = db.insertDailyRule(userId, TODAY.minusDays(10));
        long sport = db.insertTask(userId, "Sport", rule);
        db.insertOccurrence(sport, userId, rule, TODAY, "MISSED");

        Response response = graphQl.execute(DAILY_SCORE, Map.of("date", TODAY.toString()), token).assertNoErrors();

        assertThat(globalScoreOf(response)).isNotNull().isZero();
    }

    @Test
    void pastDayIsReadFromTheClosedDailyScore() throws Exception {
        LocalDate lastWeek = TODAY.minusDays(7);
        db.insertDailyScore(userId, lastWeek, new BigDecimal("83.33"));

        Response response = graphQl.execute(DAILY_SCORE, Map.of("date", lastWeek.toString()), token).assertNoErrors();

        assertThat(globalScoreOf(response)).isCloseTo(83.33, within(0.01));
    }

    @Test
    void heatmapNeverTurnsMissingDaysIntoZero() throws Exception {
        db.insertDailyScore(userId, LocalDate.of(2026, 1, 10), new BigDecimal("80.00"));
        db.insertDailyScore(userId, LocalDate.of(2026, 1, 11), null);          // jour neutre explicite
        db.insertDailyScore(userId, LocalDate.of(2026, 1, 12), new BigDecimal("0.00")); // vrai zéro
        db.insertDailyScore(userId, LocalDate.of(2025, 12, 31), new BigDecimal("50.00")); // autre année

        Response response = graphQl.execute(HEATMAP, Map.of("year", 2026), token).assertNoErrors();

        List<String> dates = response.path("$.data.heatmap[*].date");
        assertThat(dates).contains("2026-01-10", "2026-01-12").doesNotContain("2025-12-31");
        assertThat(response.<List<Object>>path("$.data.heatmap[?(@.date == '2026-01-10')].globalScore"))
                .singleElement().satisfies(score -> assertThat(((Number) score).doubleValue()).isCloseTo(80.0, within(0.01)));
        assertThat(response.<List<Object>>path("$.data.heatmap[?(@.globalScore == 0)].date"))
                .as("seul le 12 janvier est un vrai zéro ; aucun jour sans donnée ne doit apparaître à 0")
                .containsExactly("2026-01-12");
    }

    @Test
    void heatmapOnlyShowsTheCurrentUsersScores() throws Exception {
        long other = db.insertUser("autre@test.dev");
        db.insertDailyScore(other, LocalDate.of(2026, 2, 1), new BigDecimal("99.00"));

        Response response = graphQl.execute(HEATMAP, Map.of("year", 2026), token).assertNoErrors();

        assertThat(response.<List<String>>path("$.data.heatmap[*].date")).doesNotContain("2026-02-01");
    }

    @Test
    void requiresAuthentication() throws Exception {
        graphQl.execute(DAILY_SCORE, Map.of("date", TODAY.toString()), null).assertUnauthenticated();
    }
}
