package com.baboux.perso.habittracker.batch;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.TestDatabase;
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

import java.sql.Date;
import java.time.LocalDate;
import java.util.Map;

import static com.baboux.perso.habittracker.support.FixedClockConfig.TODAY;
import static java.time.DayOfWeek.MONDAY;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tâche 5.1 — job nocturne {@code nightlyMaintenanceJob} (plan §6), sur une vraie PostgreSQL 17.
 *
 * <p>Le point le plus important : <b>lancer le job deux fois sur la même base ne duplique rien</b>
 * et ne ré-applique aucun effet (un gel n'est pas consommé deux fois, un streak n'est pas cassé deux fois).
 *
 * <p>Contrat : un bean {@code Job} nommé {@code nightlyMaintenanceJob}, "aujourd'hui" lu via le bean {@code Clock}
 * (ici figé à {@code FixedClockConfig.TODAY} = 2026-03-15, donc la veille = 2026-03-14),
 * {@code spring.batch.job.enabled=false}. Les tables de métadonnées Spring Batch doivent exister
 * (migration Flyway dédiée ou {@code spring.batch.jdbc.initialize-schema}).
 */
@IntegrationTest
class NightlyMaintenanceJobIT extends AbstractPostgresIT {

    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final LocalDate WINDOW_END = TODAY.plusDays(30);

    @Autowired
    JobOperator jobOperator;

    @Autowired
    @Qualifier("nightlyMaintenanceJob")
    Job nightlyMaintenanceJob;

    @Autowired
    JdbcTemplate jdbc;

    TestDatabase db;
    long userId;

    long dailyTask;
    long mondayTask;
    long endedTask;
    long frozenHabit;
    long brokenHabit;
    long doneHabit;
    long newHabit;

    @BeforeEach
    void seed() {
        db = new TestDatabase(jdbc);
        db.truncateAll();
        userId = db.insertUser("batch@test.dev");
        LocalDate march1 = LocalDate.of(2026, 3, 1);

        // --- tâches récurrentes ---
        long dailyRule = db.insertDailyRule(userId, march1);
        dailyTask = db.insertTask(userId, "Quotidienne", dailyRule);
        db.insertOccurrence(dailyTask, userId, dailyRule, TODAY.minusDays(3), "SKIPPED");
        db.insertOccurrence(dailyTask, userId, dailyRule, TODAY.minusDays(2), "PENDING"); // doit passer MISSED
        db.insertOccurrence(dailyTask, userId, dailyRule, YESTERDAY, "DONE");
        db.insertOccurrence(dailyTask, userId, dailyRule, TODAY.plusDays(2), "DONE");     // cochée en avance

        long mondayRule = db.insertWeeklyRule(userId, march1, MONDAY);
        mondayTask = db.insertTask(userId, "Le lundi", mondayRule);

        long endedRule = db.insertDailyRuleEndingOn(userId, march1, LocalDate.of(2026, 3, 10));
        endedTask = db.insertTask(userId, "Terminée", endedRule);

        // --- habitudes DAILY binaires ---
        frozenHabit = db.insertBinaryHabit(userId, "Avec gel", db.insertDailyRule(userId, march1), 5, 5, 1, 5);
        brokenHabit = db.insertBinaryHabit(userId, "Sans gel", db.insertDailyRule(userId, march1), 4, 10, 0, 4);
        doneHabit = db.insertBinaryHabit(userId, "Faite hier", db.insertDailyRule(userId, march1), 3, 3, 0, 3);
        db.insertHabitEntry(doneHabit, userId, YESTERDAY, "DONE");
        newHabit = db.insertBinaryHabit(userId, "Créée aujourd'hui", db.insertDailyRule(userId, TODAY), 0, 0, 0, 0);
    }

    private JobExecution runJob() throws Exception {
        JobExecution execution = jobOperator.start(nightlyMaintenanceJob,
                new JobParametersBuilder().addLong("run.id", System.nanoTime()).toJobParameters());
        assertThat(execution.getStatus()).as("statut du job : %s", execution.getAllFailureExceptions()).isEqualTo(BatchStatus.COMPLETED);
        return execution;
    }

    private int occurrencesOf(long taskId) {
        return db.count("SELECT count(*) FROM task_occurrence WHERE task_id = ? AND occurrence_date BETWEEN ? AND ?",
                taskId, Date.valueOf(TODAY), Date.valueOf(WINDOW_END));
    }

    private String occurrenceStatus(long taskId, LocalDate date) {
        return jdbc.queryForObject("SELECT status::text FROM task_occurrence WHERE task_id = ? AND occurrence_date = ?",
                String.class, taskId, Date.valueOf(date));
    }

    private Map<String, Object> streakOf(long habitId) {
        return jdbc.queryForMap("SELECT current_streak, best_streak, streak_freeze_stock FROM habit WHERE id = ?", habitId);
    }

    private int entriesOf(long habitId, LocalDate date) {
        return db.count("SELECT count(*) FROM habit_entry WHERE habit_id = ? AND entry_date = ?", habitId, Date.valueOf(date));
    }

    // ------------------------------------------------------------------------------------------
    // Idempotence (critère "Fait quand")
    // ------------------------------------------------------------------------------------------

    @Test
    void runningTwiceDuplicatesNothing() throws Exception {
        runJob();
        int occurrencesAfterFirstRun = db.count("SELECT count(*) FROM task_occurrence");
        int entriesAfterFirstRun = db.count("SELECT count(*) FROM habit_entry");
        int scoresAfterFirstRun = db.count("SELECT count(*) FROM daily_score");

        runJob();

        assertThat(db.count("SELECT count(*) FROM task_occurrence")).isEqualTo(occurrencesAfterFirstRun);
        assertThat(db.count("SELECT count(*) FROM habit_entry")).isEqualTo(entriesAfterFirstRun);
        assertThat(db.count("SELECT count(*) FROM daily_score")).isEqualTo(scoresAfterFirstRun);
        assertThat(db.count("""
                SELECT count(*) FROM (
                  SELECT task_id, occurrence_date FROM task_occurrence GROUP BY task_id, occurrence_date HAVING count(*) > 1
                ) duplicates""")).isZero();
    }

    @Test
    void runningTwiceDoesNotReapplyStreakSideEffects() throws Exception {
        runJob();
        runJob();

        assertThat(streakOf(frozenHabit)).as("un seul gel consommé, pas deux")
                .containsEntry("current_streak", 5).containsEntry("streak_freeze_stock", 0);
        assertThat(streakOf(brokenHabit)).containsEntry("current_streak", 0).containsEntry("best_streak", 10);
        assertThat(entriesOf(frozenHabit, YESTERDAY)).isEqualTo(1);
        assertThat(entriesOf(brokenHabit, YESTERDAY)).isEqualTo(1);
    }

    // ------------------------------------------------------------------------------------------
    // Step occurrenceMaterializationStep
    // ------------------------------------------------------------------------------------------

    @Test
    void materializesTheSlidingWindowTodayToTodayPlus30() throws Exception {
        runJob();

        assertThat(occurrencesOf(dailyTask)).as("31 jours de [J, J+30]").isEqualTo(31);
        // lundis entre le 15/03 et le 14/04/2026 : 16, 23, 30 mars, 6 et 13 avril
        assertThat(occurrencesOf(mondayTask)).isEqualTo(5);
        assertThat(occurrencesOf(endedTask)).as("règle terminée le 10/03").isZero();
        assertThat(db.count("SELECT count(*) FROM task_occurrence WHERE task_id = ? AND occurrence_date > ?",
                dailyTask, Date.valueOf(WINDOW_END))).as("rien au-delà de J+30").isZero();
    }

    @Test
    void materializationKeepsExistingRowsUntouched() throws Exception {
        runJob();

        assertThat(occurrenceStatus(dailyTask, TODAY.plusDays(2))).as("ON CONFLICT DO NOTHING").isEqualTo("DONE");
        assertThat(occurrenceStatus(dailyTask, TODAY)).isEqualTo("PENDING");
    }

    @Test
    void materializedRowsCarryUserAndRuleVersion() throws Exception {
        runJob();

        assertThat(db.count("SELECT count(*) FROM task_occurrence WHERE task_id = ? AND (user_id <> ? OR recurrence_rule_id IS NULL)",
                mondayTask, userId)).isZero();
    }

    // ------------------------------------------------------------------------------------------
    // Step missedOccurrenceClosingStep
    // ------------------------------------------------------------------------------------------

    @Test
    void closesPastPendingOccurrencesAsMissedOnly() throws Exception {
        runJob();

        assertThat(occurrenceStatus(dailyTask, TODAY.minusDays(2))).isEqualTo("MISSED");
        assertThat(occurrenceStatus(dailyTask, TODAY.minusDays(3))).as("SKIPPED reste SKIPPED").isEqualTo("SKIPPED");
        assertThat(occurrenceStatus(dailyTask, YESTERDAY)).as("DONE reste DONE").isEqualTo("DONE");
        assertThat(occurrenceStatus(dailyTask, TODAY)).as("aujourd'hui n'est pas encore passé").isEqualTo("PENDING");
    }

    // ------------------------------------------------------------------------------------------
    // Step habitMissDetectionStep
    // ------------------------------------------------------------------------------------------

    @Test
    void missedDayWithFreezeInStockConsumesAFreeze() throws Exception {
        runJob();

        assertThat(streakOf(frozenHabit)).containsEntry("current_streak", 5).containsEntry("streak_freeze_stock", 0);
        assertThat(jdbc.queryForObject("SELECT status::text || '/' || source::text FROM habit_entry WHERE habit_id = ? AND entry_date = ?",
                String.class, frozenHabit, Date.valueOf(YESTERDAY))).isEqualTo("FROZEN/SYSTEM_FREEZE");
    }

    @Test
    void missedDayWithoutFreezeBreaksTheStreakButKeepsTheRecord() throws Exception {
        runJob();

        assertThat(streakOf(brokenHabit)).containsEntry("current_streak", 0).containsEntry("best_streak", 10);
        assertThat(jdbc.queryForObject("SELECT status::text || '/' || source::text FROM habit_entry WHERE habit_id = ? AND entry_date = ?",
                String.class, brokenHabit, Date.valueOf(YESTERDAY))).isEqualTo("MISSED/SYSTEM_MISSED");
    }

    @Test
    void habitDoneYesterdayIsLeftAlone() throws Exception {
        runJob();

        assertThat(streakOf(doneHabit)).containsEntry("current_streak", 3);
        assertThat(entriesOf(doneHabit, YESTERDAY)).isEqualTo(1);
    }

    @Test
    void habitThatDidNotExistYesterdayIsNotMissed() throws Exception {
        runJob();

        assertThat(entriesOf(newHabit, YESTERDAY)).isZero();
    }

    @Test
    void inactiveHabitIsNotMissed() throws Exception {
        jdbc.update("UPDATE habit SET is_active = false WHERE id = ?", brokenHabit);

        runJob();

        assertThat(entriesOf(brokenHabit, YESTERDAY)).isZero();
        assertThat(streakOf(brokenHabit)).containsEntry("current_streak", 4);
    }

    // ------------------------------------------------------------------------------------------
    // Step dailyScoreClosingStep
    // ------------------------------------------------------------------------------------------

    @Test
    void closesYesterdaysDailyScoreOnce() throws Exception {
        runJob();

        assertThat(db.count("SELECT count(*) FROM daily_score WHERE user_id = ? AND score_date = ?", userId, Date.valueOf(YESTERDAY)))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT global_score FROM daily_score WHERE user_id = ? AND score_date = ?",
                java.math.BigDecimal.class, userId, Date.valueOf(YESTERDAY)))
                .as("la veille avait des éléments prévus : score non neutre").isNotNull();
    }

    @Test
    void userWithNothingPlannedYesterdayGetsANeutralScore() throws Exception {
        long idle = db.insertUser("idle@test.dev");

        runJob();

        var scores = jdbc.queryForList("SELECT global_score FROM daily_score WHERE user_id = ? AND score_date = ?",
                java.math.BigDecimal.class, idle, Date.valueOf(YESTERDAY));
        assertThat(scores).as("pas de ligne, ou une ligne à NULL — jamais 0").allSatisfy(score -> assertThat(score).isNull());
    }
}
