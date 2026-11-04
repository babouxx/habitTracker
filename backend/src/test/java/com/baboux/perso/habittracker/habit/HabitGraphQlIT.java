package com.baboux.perso.habittracker.habit;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.AuthSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport.Response;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.baboux.perso.habittracker.support.FixedClockConfig.TODAY;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tâche 4.3 — GraphQL Habit : CRUD + {@code logHabitEntry}.
 *
 * <p>Contrat de schéma attendu (en plus de celui de {@code TaskGraphQlIT}) :
 * <pre>
 * enum HabitTrackingType { BINARY QUANTITATIVE SCALE }
 * enum HabitEntryStatus { DONE MISSED SKIPPED FROZEN }
 * type Habit { id: ID!  name: String!  trackingType: HabitTrackingType!  isActive: Boolean!  category: Category
 *              currentStreak: Int!  bestStreak: Int!  streakFreezeStock: Int!
 *              entries(from: Date!, to: Date!): [HabitEntry!]! }
 * type HabitEntry { id: ID!  date: Date!  status: HabitEntryStatus!  value: Float  note: String }
 * input CreateHabitInput { name: String!  trackingType: HabitTrackingType!  categoryId: ID  recurrence: RecurrenceInput
 *                          targetValue: Float  unit: String }
 * input UpdateHabitInput { name: String  categoryId: ID  isActive: Boolean }
 *
 * type Query    { habits: [Habit!]!   habit(id: ID!): Habit }
 * type Mutation { createHabit(input: CreateHabitInput!): Habit!
 *                 updateHabit(id: ID!, input: UpdateHabitInput!): Habit!
 *                 logHabitEntry(habitId: ID!, date: Date!, done: Boolean, value: Float, note: String): HabitEntry }   # null = coche retirée
 * </pre>
 *
 * <p>"Aujourd'hui" = {@code FixedClockConfig.TODAY} (bean {@code Clock} injecté).
 * Entrée du jour → mise à jour incrémentale du streak ; entrée d'un jour passé (backfill) → recalcul complet (plan §7).
 */
@IntegrationTest
class HabitGraphQlIT extends AbstractPostgresIT {

    private static final String CREATE = """
            mutation($input: CreateHabitInput!) {
              createHabit(input: $input) { id name trackingType isActive currentStreak bestStreak streakFreezeStock }
            }""";

    private static final String LOG = """
            mutation($habitId: ID!, $date: Date!, $done: Boolean, $note: String) {
              logHabitEntry(habitId: $habitId, date: $date, done: $done, note: $note) { id date status note }
            }""";

    private static final String GET = """
            query($id: ID!, $from: Date!, $to: Date!) {
              habit(id: $id) { id name currentStreak bestStreak streakFreezeStock entries(from: $from, to: $to) { date status note } }
            }""";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    GraphQlSupport graphQl;
    String token;

    @BeforeEach
    void setUp() throws Exception {
        new TestDatabase(jdbc).truncateAll();
        graphQl = new GraphQlSupport(mvc);
        token = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "habits@test.dev"));
    }

    private Map<String, Object> dailyBinary(String name) {
        return Map.of("name", name, "trackingType", "BINARY",
                "recurrence", Map.of("type", "DAILY", "startDate", TODAY.minusDays(30).toString()));
    }

    private String createHabitId(String name, String bearer) throws Exception {
        return graphQl.execute(CREATE, Map.of("input", dailyBinary(name)), bearer).assertNoErrors().path("$.data.createHabit.id");
    }

    private Response log(String habitId, String date, Boolean done, String note) throws Exception {
        Map<String, Object> vars = new HashMap<>();
        vars.put("habitId", habitId);
        vars.put("date", date);
        vars.put("done", done);
        vars.put("note", note);
        return graphQl.execute(LOG, vars, token);
    }

    private Response getHabit(String id) throws Exception {
        return graphQl.execute(GET, Map.of("id", id, "from", TODAY.minusDays(30).toString(), "to", TODAY.toString()), token);
    }

    @Nested
    class CreateAndRead {

        @Test
        void newHabitStartsWithAnEmptyStreak() throws Exception {
            Response response = graphQl.execute(CREATE, Map.of("input", dailyBinary("Lire 10 pages")), token).assertNoErrors();

            assertThat(response.<String>path("$.data.createHabit.name")).isEqualTo("Lire 10 pages");
            assertThat(response.<String>path("$.data.createHabit.trackingType")).isEqualTo("BINARY");
            assertThat(response.<Boolean>path("$.data.createHabit.isActive")).isTrue();
            assertThat(response.<Integer>path("$.data.createHabit.currentStreak")).isZero();
            assertThat(response.<Integer>path("$.data.createHabit.bestStreak")).isZero();
            assertThat(response.<Integer>path("$.data.createHabit.streakFreezeStock")).isZero();
        }

        @Test
        void quantitativeHabitCanBeCreated() throws Exception {
            Map<String, Object> input = Map.of("name", "Eau", "trackingType", "QUANTITATIVE", "targetValue", 2.0, "unit", "L",
                    "recurrence", Map.of("type", "DAILY", "startDate", TODAY.toString()));

            graphQl.execute(CREATE, Map.of("input", input), token).assertNoErrors();
        }

        @Test
        void blankNameIsAValidationError() throws Exception {
            graphQl.execute(CREATE, Map.of("input", dailyBinary("  ")), token).assertErrorCode("VALIDATION");
        }

        @Test
        void habitsListsOnlyTheCurrentUsersHabits() throws Exception {
            createHabitId("Sport", token);
            String other = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "autre@test.dev"));
            createHabitId("Pas à moi", other);

            Response response = graphQl.execute("{ habits { name } }", token).assertNoErrors();

            assertThat(response.<List<String>>path("$.data.habits[*].name")).containsExactly("Sport");
        }

        @Test
        void anotherUsersHabitIsNotFound() throws Exception {
            String id = createHabitId("Privée", token);
            String intruder = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "intrus@test.dev"));

            graphQl.execute(GET, Map.of("id", id, "from", TODAY.toString(), "to", TODAY.toString()), intruder)
                    .assertErrorCode("NOT_FOUND");
        }

        @Test
        void requiresAuthentication() throws Exception {
            graphQl.execute("{ habits { name } }", null).assertUnauthenticated();
        }
    }

    @Nested
    class UpdateHabit {

        private static final String UPDATE = """
                mutation($id: ID!, $input: UpdateHabitInput!) { updateHabit(id: $id, input: $input) { name isActive } }""";

        @Test
        void renamesAndDeactivates() throws Exception {
            String id = createHabitId("Avant", token);

            Response response = graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("name", "Après", "isActive", false)), token)
                    .assertNoErrors();

            assertThat(response.<String>path("$.data.updateHabit.name")).isEqualTo("Après");
            assertThat(response.<Boolean>path("$.data.updateHabit.isActive")).isFalse();
        }

        @Test
        void blankNameIsAValidationError() throws Exception {
            String id = createHabitId("Nom", token);

            graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("name", "")), token).assertErrorCode("VALIDATION");
        }
    }

    @Nested
    class Goals {

        private static final String LOG_VALUE = """
                mutation($habitId: ID!, $date: Date!, $value: Float) {
                  logHabitEntry(habitId: $habitId, date: $date, value: $value) { status value }
                }""";

        private String createGoal(String input) throws Exception {
            return graphQl.execute("mutation { createHabit(input: " + input + ") { id } }", token)
                    .assertNoErrors().path("$.data.createHabit.id");
        }

        private String statusAfterLogging(String id, double value) throws Exception {
            return graphQl.execute(LOG_VALUE, Map.of("habitId", id, "date", TODAY.toString(), "value", value), token)
                    .assertNoErrors().path("$.data.logHabitEntry.status");
        }

        @Test
        void reachingATargetIsDone() throws Exception {
            String id = createGoal("{ name: \"Pages\", goalType: AT_LEAST, targetValue: 20.5, unit: \"pages\" }");

            assertThat(statusAfterLogging(id, 20.0)).isEqualTo("MISSED");
            assertThat(statusAfterLogging(id, 20.5)).isEqualTo("DONE");
        }

        @Test
        void stayingUnderALimitIsDone() throws Exception {
            String id = createGoal("{ name: \"Cafés\", goalType: AT_MOST, targetValue: 3 }");

            assertThat(statusAfterLogging(id, 3.0)).isEqualTo("DONE");
            assertThat(statusAfterLogging(id, 3.5)).isEqualTo("MISSED");
        }

        @Test
        void durationIsCountedInMinutes() throws Exception {
            String id = createGoal("{ name: \"Lecture\", goalType: DURATION, targetValue: 30 }");

            Response habit = graphQl.execute("query($id: ID!) { habit(id: $id) { goalType unit trackingType } }", Map.of("id", id), token)
                    .assertNoErrors();

            assertThat(habit.<String>path("$.data.habit.unit")).isEqualTo("min");
            assertThat(habit.<String>path("$.data.habit.trackingType")).isEqualTo("QUANTITATIVE");
            assertThat(statusAfterLogging(id, 30.0)).isEqualTo("DONE");
        }

        @Test
        void aNumericGoalNeedsATarget() throws Exception {
            graphQl.execute("mutation { createHabit(input: { name: \"Eau\", goalType: AT_LEAST }) { id } }", token)
                    .assertErrorCode("VALIDATION");
        }

        @Test
        void aNumericGoalNeedsAValueToBeLogged() throws Exception {
            String id = createGoal("{ name: \"Pages\", goalType: AT_LEAST, targetValue: 20 }");

            log(id, TODAY.toString(), true, null).assertErrorCode("VALIDATION");
        }

        @Test
        void aPartialValueTodayDoesNotBreakTheStreak() throws Exception {
            String id = createGoal("{ name: \"Pages\", goalType: AT_LEAST, targetValue: 20 }");
            graphQl.execute(LOG_VALUE, Map.of("habitId", id, "date", TODAY.minusDays(1).toString(), "value", 25.0), token).assertNoErrors();

            statusAfterLogging(id, 5.0);

            assertThat(getHabit(id).assertNoErrors().<Integer>path("$.data.habit.currentStreak"))
                    .as("la journée est encore ouverte").isEqualTo(1);
        }
    }

    @Nested
    class Edit {

        private static final String UPDATE = """
                mutation($id: ID!, $input: UpdateHabitInput!) {
                  updateHabit(id: $id, input: $input) { goalType targetValue unit timesPerWeek recurrence { type } }
                }""";

        @Test
        void goalCanBeChanged() throws Exception {
            String id = createHabitId("Lire", token);

            Response response = graphQl.execute(UPDATE, Map.of("id", id,
                    "input", Map.of("goalType", "AT_LEAST", "targetValue", 10.0, "unit", "pages")), token).assertNoErrors();

            assertThat(response.<String>path("$.data.updateHabit.goalType")).isEqualTo("AT_LEAST");
            assertThat(response.<String>path("$.data.updateHabit.unit")).isEqualTo("pages");
        }

        @Test
        void frequencyCanBecomeWeeklyAndKeepsTheOldRuleVersion() throws Exception {
            String id = createHabitId("Sport", token);

            Response response = graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("timesPerWeek", 3)), token).assertNoErrors();

            assertThat(response.<Integer>path("$.data.updateHabit.timesPerWeek")).isEqualTo(3);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM recurrence_rule WHERE superseded_by_id IS NOT NULL", Integer.class))
                    .isEqualTo(1);
        }

        @Test
        void frequencyCanGoBackToARuleAndClearsTheWeeklyTarget() throws Exception {
            String id = createHabitId("Sport", token);
            graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("timesPerWeek", 3)), token).assertNoErrors();

            Response response = graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("recurrence",
                    Map.of("type", "WEEKLY", "startDate", TODAY.toString(), "daysOfWeek", List.of(1, 3)))), token).assertNoErrors();

            assertThat(response.<Object>path("$.data.updateHabit.timesPerWeek")).isNull();
            assertThat(response.<String>path("$.data.updateHabit.recurrence.type")).isEqualTo("WEEKLY");
        }

        @Test
        void aRuleAndATimesPerWeekAreExclusive() throws Exception {
            String id = createHabitId("Sport", token);

            graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("timesPerWeek", 3,
                            "recurrence", Map.of("type", "DAILY", "startDate", TODAY.toString()))), token)
                    .assertErrorCode("VALIDATION");
        }

        @Test
        void timesPerWeekIsBetween1And7() throws Exception {
            String id = createHabitId("Sport", token);

            graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("timesPerWeek", 8)), token).assertErrorCode("VALIDATION");
        }

        @Test
        void anotherUsersHabitCannotBeEdited() throws Exception {
            String id = createHabitId("Sport", token);
            String intruder = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "intrus@test.dev"));

            graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("name", "Piraté")), intruder).assertErrorCode("NOT_FOUND");
        }
    }

    @Nested
    class LogHabitEntry {

        @Test
        void loggingTodayAsDoneStartsTheStreak() throws Exception {
            String id = createHabitId("Méditer", token);

            Response logged = log(id, TODAY.toString(), true, "10 minutes").assertNoErrors();

            assertThat(logged.<String>path("$.data.logHabitEntry.status")).isEqualTo("DONE");
            assertThat(logged.<String>path("$.data.logHabitEntry.date")).isEqualTo(TODAY.toString());
            assertThat(logged.<String>path("$.data.logHabitEntry.note")).isEqualTo("10 minutes");
            Response habit = getHabit(id).assertNoErrors();
            assertThat(habit.<Integer>path("$.data.habit.currentStreak")).isEqualTo(1);
            assertThat(habit.<Integer>path("$.data.habit.bestStreak")).isEqualTo(1);
        }

        @Test
        void loggingTheSameDayTwiceNeitherDuplicatesNorDoubleCounts() throws Exception {
            String id = createHabitId("Courir", token);

            log(id, TODAY.toString(), true, null).assertNoErrors();
            log(id, TODAY.toString(), true, "encore").assertNoErrors();

            Response habit = getHabit(id).assertNoErrors();
            assertThat(habit.<List<Object>>path("$.data.habit.entries")).hasSize(1);
            assertThat(habit.<Integer>path("$.data.habit.currentStreak")).isEqualTo(1);
        }

        @Test
        void uncheckingTodayUndoesTheIncrement() throws Exception {
            String id = createHabitId("Étirements", token);
            log(id, TODAY.minusDays(1).toString(), true, null).assertNoErrors();
            log(id, TODAY.toString(), true, null).assertNoErrors();

            log(id, TODAY.toString(), false, null).assertNoErrors();

            assertThat(getHabit(id).assertNoErrors().<Integer>path("$.data.habit.currentStreak"))
                    .as("la journée n'est pas finie : décocher aujourd'hui ne doit pas casser la série d'hier")
                    .isEqualTo(1);
        }

        /** Backfill d'un jour passé → recalcul complet depuis l'historique (plan §7). */
        @Test
        void backfillingYesterdayRecomputesTheStreak() throws Exception {
            String id = createHabitId("Lecture", token);
            log(id, TODAY.toString(), true, null).assertNoErrors();

            log(id, TODAY.minusDays(1).toString(), true, null).assertNoErrors();

            Response habit = getHabit(id).assertNoErrors();
            assertThat(habit.<Integer>path("$.data.habit.currentStreak")).isEqualTo(2);
            assertThat(habit.<Integer>path("$.data.habit.bestStreak")).isEqualTo(2);
        }

        @Test
        void futureDateIsAValidationError() throws Exception {
            String id = createHabitId("Futur", token);

            log(id, TODAY.plusDays(1).toString(), true, null).assertErrorCode("VALIDATION");
        }

        @Test
        void unknownHabitIsNotFound() throws Exception {
            String id = createHabitId("Autre", AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "autre@test.dev")));

            log(id, TODAY.toString(), true, null).assertErrorCode("NOT_FOUND");
        }

        @Test
        void entryIsWrittenWithUserSource() throws Exception {
            String id = createHabitId("Source", token);

            log(id, TODAY.toString(), true, null).assertNoErrors();

            assertThat(jdbc.queryForObject("SELECT source::text FROM habit_entry", String.class)).isEqualTo("USER");
        }
    }
}
