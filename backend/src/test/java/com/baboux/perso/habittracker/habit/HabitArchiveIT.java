package com.baboux.perso.habittracker.habit;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.AuthSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport.Response;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.TestDatabase;
import com.baboux.perso.habittracker.task.GlobalId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.baboux.perso.habittracker.support.FixedClockConfig.TODAY;
import static org.assertj.core.api.Assertions.assertThat;

/** Archivage d'une habitude : elle quitte la liste, Ma journée et le score, et ses jours archivés ne comptent pas dans le streak. */
@IntegrationTest
class HabitArchiveIT extends AbstractPostgresIT {

    private static final String ARCHIVE = "mutation($id: ID!) { archiveHabit(id: $id) { id archived } }";
    private static final String RESTORE = """
            mutation($id: ID!) { restoreHabit(id: $id) { id archived currentStreak bestStreak streakFreezeStock } }""";
    private static final String LIST = "query($archived: Boolean) { habits(archived: $archived) { name archived } }";
    private static final String BY_NAME = "query($name: String!) { archivedHabitByName(name: $name) { name archived } }";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JobOperator jobOperator;

    @Autowired
    @Qualifier("nightlyMaintenanceJob")
    Job nightlyMaintenanceJob;

    GraphQlSupport graphQl;
    TestDatabase db;
    String token;
    long userId;

    @BeforeEach
    void setUp() throws Exception {
        db = new TestDatabase(jdbc);
        db.truncateAll();
        graphQl = new GraphQlSupport(mvc);
        token = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "archive@test.dev"));
        userId = jdbc.queryForObject("SELECT id FROM app_user WHERE email = 'archive@test.dev'", Long.class);
    }

    private long dailyHabit(String name) {
        return db.insertBinaryHabit(userId, name, db.insertDailyRule(userId, TODAY.minusDays(40)), 0, 0, 0, 0);
    }

    private Response archive(long habitId, String bearer) throws Exception {
        return graphQl.execute(ARCHIVE, Map.of("id", GlobalId.encode("Habit", habitId)), bearer);
    }

    private Response restore(long habitId) throws Exception {
        return graphQl.execute(RESTORE, Map.of("id", GlobalId.encode("Habit", habitId)), token);
    }

    private List<String> names(boolean archived) throws Exception {
        return graphQl.execute(LIST, Map.of("archived", archived), token).assertNoErrors().path("$.data.habits[*].name");
    }

    private void openPeriod(long habitId, LocalDate archivedOn) {
        jdbc.update("INSERT INTO habit_archive_period (habit_id, archived_on) VALUES (?, ?)", habitId, Date.valueOf(archivedOn));
    }

    private int periods(long habitId) {
        return db.count("SELECT count(*) FROM habit_archive_period WHERE habit_id = ?", habitId);
    }

    private void doneRange(long habitId, LocalDate from, LocalDate to) {
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            db.insertHabitEntry(habitId, userId, day, "DONE");
        }
    }

    private void runJob() throws Exception {
        JobExecution execution = jobOperator.start(nightlyMaintenanceJob,
                new JobParametersBuilder().addLong("run.id", System.nanoTime()).toJobParameters());
        assertThat(execution.getStatus()).as("%s", execution.getAllFailureExceptions()).isEqualTo(BatchStatus.COMPLETED);
    }

    @Test
    void archivedHabitLeavesTheListAndToday() throws Exception {
        dailyHabit("Sport");
        long gone = dailyHabit("Lire");

        Response response = archive(gone, token).assertNoErrors();

        assertThat(response.<Boolean>path("$.data.archiveHabit.archived")).isTrue();
        assertThat(names(false)).containsExactly("Sport");
        Response today = graphQl.execute("{ today { habits { name } } }", token).assertNoErrors();
        assertThat(today.<List<String>>path("$.data.today.habits[*].name")).containsExactly("Sport");
    }

    @Test
    void archivedListShowsIt() throws Exception {
        dailyHabit("Sport");
        archive(dailyHabit("Lire"), token).assertNoErrors();

        Response response = graphQl.execute(LIST, Map.of("archived", true), token).assertNoErrors();

        assertThat(response.<List<String>>path("$.data.habits[*].name")).containsExactly("Lire");
        assertThat(response.<List<Boolean>>path("$.data.habits[*].archived")).containsExactly(true);
    }

    @Test
    void archivedHabitIsSkippedByTheNightlyJobAndTheScore() throws Exception {
        long done = dailyHabit("Sport");
        long gone = dailyHabit("Lire");
        db.insertHabitEntry(done, userId, TODAY, "DONE");
        archive(gone, token).assertNoErrors();

        runJob();

        assertThat(db.count("SELECT count(*) FROM habit_entry WHERE habit_id = ? AND entry_date = ?", gone,
                Date.valueOf(TODAY.minusDays(1)))).isZero();
        Response score = graphQl.execute("{ dailyScore(date: \"" + TODAY + "\") { globalScore } }", token).assertNoErrors();
        assertThat(score.<Number>path("$.data.dailyScore.globalScore").doubleValue()).isEqualTo(100.0);
    }

    @Test
    void restoreBringsBackStreakFreezesAndHistory() throws Exception {
        long habit = dailyHabit("Lire");
        doneRange(habit, TODAY.minusDays(12), TODAY.minusDays(1));   // 12 jours : 2 gels gagnés
        archive(habit, token).assertNoErrors();

        Response response = restore(habit).assertNoErrors();

        assertThat(response.<Boolean>path("$.data.restoreHabit.archived")).isFalse();
        assertThat(response.<Integer>path("$.data.restoreHabit.currentStreak")).isEqualTo(12);
        assertThat(response.<Integer>path("$.data.restoreHabit.streakFreezeStock")).isEqualTo(2);
        assertThat(names(false)).containsExactly("Lire");
        assertThat(db.count("SELECT count(*) FROM habit_entry WHERE habit_id = ?", habit)).isEqualTo(12);
    }

    @Test
    void archivedDaysAreNeutralAfterRestore() throws Exception {
        long habit = dailyHabit("Lire");
        doneRange(habit, TODAY.minusDays(22), TODAY.minusDays(11));   // 12 jours : streak 12, 2 gels
        openPeriod(habit, TODAY.minusDays(10));                       // 10 jours sans saisie, jusqu'à aujourd'hui

        Response response = restore(habit).assertNoErrors();

        assertThat(response.<Integer>path("$.data.restoreHabit.currentStreak")).isEqualTo(12);
        assertThat(response.<Integer>path("$.data.restoreHabit.streakFreezeStock")).isEqualTo(2);
    }

    @Test
    void twoArchivePeriodsAreBothNeutral() throws Exception {
        long habit = dailyHabit("Lire");
        doneRange(habit, TODAY.minusDays(22), TODAY.minusDays(11));
        jdbc.update("INSERT INTO habit_archive_period (habit_id, archived_on, restored_on) VALUES (?, ?, ?)",
                habit, Date.valueOf(TODAY.minusDays(10)), Date.valueOf(TODAY.minusDays(6)));
        db.insertHabitEntry(habit, userId, TODAY.minusDays(6), "DONE");   // le seul jour libre entre les deux périodes
        openPeriod(habit, TODAY.minusDays(5));

        Response response = restore(habit).assertNoErrors();

        assertThat(response.<Integer>path("$.data.restoreHabit.currentStreak")).isEqualTo(13);
        assertThat(response.<Integer>path("$.data.restoreHabit.streakFreezeStock")).isEqualTo(2);
    }

    @Test
    void archivingTwiceIsANoOp() throws Exception {
        long habit = dailyHabit("Lire");

        archive(habit, token).assertNoErrors();
        Response again = archive(habit, token).assertNoErrors();

        assertThat(again.<Boolean>path("$.data.archiveHabit.archived")).isTrue();
        assertThat(periods(habit)).isEqualTo(1);
    }

    @Test
    void restoringAnActiveHabitIsANoOp() throws Exception {
        long habit = dailyHabit("Lire");

        Response response = restore(habit).assertNoErrors();

        assertThat(response.<Boolean>path("$.data.restoreHabit.archived")).isFalse();
        assertThat(periods(habit)).isZero();
    }

    @Test
    void archivedByNameIgnoresCaseAndExtraSpaces() throws Exception {
        archive(dailyHabit("Lire le soir"), token).assertNoErrors();

        Response response = graphQl.execute(BY_NAME, Map.of("name", "  LIRE  le   soir "), token).assertNoErrors();

        assertThat(response.<String>path("$.data.archivedHabitByName.name")).isEqualTo("Lire le soir");
    }

    @Test
    void archivedByNameReturnsTheMostRecentlyArchived() throws Exception {
        long older = dailyHabit("Lire");
        long newer = dailyHabit("lire");
        openPeriod(older, TODAY.minusDays(20));
        openPeriod(newer, TODAY.minusDays(3));

        Response response = graphQl.execute(BY_NAME, Map.of("name", "Lire"), token).assertNoErrors();

        assertThat(response.<String>path("$.data.archivedHabitByName.name")).isEqualTo("lire");
    }

    @Test
    void archivedByNameReturnsNullForAnActiveHabit() throws Exception {
        dailyHabit("Lire");

        Response response = graphQl.execute(BY_NAME, Map.of("name", "Lire"), token).assertNoErrors();

        assertThat(response.<Object>path("$.data.archivedHabitByName")).isNull();
    }

    @Test
    void archivedByNameDoesNotSeeAnotherUser() throws Exception {
        archive(dailyHabit("Lire"), token).assertNoErrors();
        String other = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "autre@test.dev"));

        Response response = graphQl.execute(BY_NAME, Map.of("name", "Lire"), other).assertNoErrors();

        assertThat(response.<Object>path("$.data.archivedHabitByName")).isNull();
    }

    @Test
    void archiveOfAnotherUsersHabitIsNotFound() throws Exception {
        long habit = dailyHabit("Lire");
        String other = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "intrus@test.dev"));

        archive(habit, other).assertErrorCode("NOT_FOUND");
        assertThat(periods(habit)).isZero();
    }
}
