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
 *                 logHabitEntry(habitId: ID!, date: Date!, done: Boolean, value: Float, note: String): HabitEntry! }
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
