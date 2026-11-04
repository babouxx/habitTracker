package com.baboux.perso.habittracker.today;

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

import java.util.List;
import java.util.Map;

import static com.baboux.perso.habittracker.support.FixedClockConfig.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Écran "Ma journée" : tâches dues ou en retard, rappels, habitudes prévues. Il est 09:00 à Paris le 2026-03-15. */
@IntegrationTest
class TodayGraphQlIT extends AbstractPostgresIT {

    private static final String TODAY_QUERY = """
            query { today {
              date score
              tasks { title }
              reminders { title }
              upcomingReminders { title }
              habits { name doneThisWeek }
            } }""";

    private static final String CREATE_TASK = "mutation($input: CreateTaskInput!) { createTask(input: $input) { id } }";

    private static final String LOG = """
            mutation($id: ID!, $d: Date!, $done: Boolean, $value: Float) {
              logHabitEntry(habitId: $id, date: $d, done: $done, value: $value) { id status }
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
        token = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "today@test.dev"));
    }

    private void createTask(Map<String, Object> input) throws Exception {
        graphQl.execute(CREATE_TASK, Map.of("input", input), token).assertNoErrors();
    }

    private String createHabit(String input) throws Exception {
        return graphQl.execute("mutation { createHabit(input: " + input + ") { id } }", token)
                .assertNoErrors().path("$.data.createHabit.id");
    }

    private Response today() throws Exception {
        return graphQl.execute(TODAY_QUERY, token).assertNoErrors();
    }

    private double score() throws Exception {
        return today().<Number>path("$.data.today.score").doubleValue();
    }

    @Test
    void openOverdueTaskStaysVisibleButDoneOverdueTaskDoesNot() throws Exception {
        createTask(Map.of("title", "En retard", "dueAt", "2026-03-10T08:00:00Z"));
        createTask(Map.of("title", "Aujourd'hui", "dueAt", "2026-03-15T08:00:00Z"));
        createTask(Map.of("title", "Demain", "dueAt", "2026-03-16T08:00:00Z"));
        createTask(Map.of("title", "Finie", "dueAt", "2026-03-10T08:00:00Z"));
        jdbc.update("UPDATE task SET status = 'DONE' WHERE title = 'Finie'");

        assertThat(today().<List<String>>path("$.data.today.tasks[*].title")).containsExactly("En retard", "Aujourd'hui");
    }

    @Test
    void reminderAppearsOnceItsTimeHasCome() throws Exception {
        createTask(Map.of("title", "Passé", "remindAt", "2026-03-15T07:30:00Z"));   // 08:30 à Paris
        createTask(Map.of("title", "Futur", "remindAt", "2026-03-15T17:00:00Z"));
        createTask(Map.of("title", "Sans rappel"));

        Response response = today();

        assertThat(response.<List<String>>path("$.data.today.reminders[*].title")).containsExactly("Passé");
        assertThat(response.<List<String>>path("$.data.today.upcomingReminders[*].title")).containsExactly("Futur");
    }

    @Test
    void reminderOfADoneTaskDisappears() throws Exception {
        createTask(Map.of("title", "Faite", "remindAt", "2026-03-15T07:30:00Z"));
        jdbc.update("UPDATE task SET status = 'DONE'");

        assertThat(today().<List<String>>path("$.data.today.reminders[*].title")).isEmpty();
    }

    @Test
    void taskAlreadyDueTodayIsNotListedTwiceAsAReminder() throws Exception {
        createTask(Map.of("title", "Les deux", "dueAt", "2026-03-15T17:00:00Z", "remindAt", "2026-03-15T07:30:00Z"));

        Response response = today();

        assertThat(response.<List<String>>path("$.data.today.tasks[*].title")).containsExactly("Les deux");
        assertThat(response.<List<String>>path("$.data.today.reminders[*].title")).isEmpty();
    }

    @Test
    void dueHabitIsListedAndCountsUntilChecked() throws Exception {
        String id = createHabit("{ name: \"Lire\", trackingType: BINARY }");
        assertThat(today().<List<String>>path("$.data.today.habits[*].name")).containsExactly("Lire");
        assertThat(score()).isZero();

        graphQl.execute(LOG, Map.of("id", id, "d", TODAY.toString(), "done", true), token).assertNoErrors();

        assertThat(score()).isCloseTo(100.0, within(0.01));
    }

    @Test
    void numericGoalScoresThePartReached() throws Exception {
        String id = createHabit("{ name: \"Pages\", goalType: AT_LEAST, targetValue: 20, unit: \"pages\" }");

        graphQl.execute(LOG, Map.of("id", id, "d", TODAY.toString(), "value", 5.0), token).assertNoErrors();

        assertThat(score()).isCloseTo(25.0, within(0.01));
    }

    @Test
    void limitWithoutEntryCountsAsReached() throws Exception {
        createHabit("{ name: \"Cafés\", goalType: AT_MOST, targetValue: 3 }");

        assertThat(score()).isCloseTo(100.0, within(0.01));
    }

    @Test
    void weeklyHabitLeavesTheListOnceItsTargetIsReachedButDoesNotPenalizeFreeDays() throws Exception {
        String id = createHabit("{ name: \"Sport\", goalType: BINARY, timesPerWeek: 1 }");
        Response before = today();
        assertThat(before.<Object>path("$.data.today.score")).as("un jour libre est neutre, pas 0").isNull();

        // 2026-03-15 est un dimanche : le jeudi précédent est dans la même semaine
        jdbc.update("""
                INSERT INTO habit_entry (habit_id, user_id, entry_date, status)
                SELECT id, user_id, DATE '2026-03-12', 'DONE' FROM habit""");

        assertThat(today().<List<String>>path("$.data.today.habits[*].name")).isEmpty();
        graphQl.execute("query($id: ID!) { habit(id: $id) { doneThisWeek } }", Map.of("id", id), token).assertNoErrors();
    }

    @Test
    void meReturnsTheAccountAndItsTimezone() throws Exception {
        Response response = graphQl.execute("{ me { email timezone } }", token).assertNoErrors();

        assertThat(response.<String>path("$.data.me.email")).isEqualTo("today@test.dev");
        assertThat(response.<String>path("$.data.me.timezone")).isEqualTo("Europe/Paris");
    }

    @Test
    void requiresAuthentication() throws Exception {
        graphQl.execute(TODAY_QUERY, null).assertUnauthenticated();
    }
}
