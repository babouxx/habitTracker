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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

import static com.baboux.perso.habittracker.support.FixedClockConfig.TODAY;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tâche 5.1 — job nocturne {@code nightlyMaintenanceJob} (plan §6), sur une vraie PostgreSQL 17.
 *
 * <p>Le point le plus important : <b>lancer le job deux fois sur la même base ne duplique rien</b>
 * et ne ré-applique aucun effet (un gel n'est pas consommé deux fois, un streak n'est pas cassé deux fois).
 *
 * <p>Contrat : un bean {@code Job} nommé {@code nightlyMaintenanceJob}, "aujourd'hui" lu via le bean {@code Clock}
 * (ici figé à {@code FixedClockConfig.TODAY} = dimanche 2026-03-15, donc la veille = 2026-03-14).
 */
@IntegrationTest
class NightlyMaintenanceJobIT extends AbstractPostgresIT {

    private static final LocalDate YESTERDAY = TODAY.minusDays(1);

    @Autowired
    JobOperator jobOperator;

    @Autowired
    @Qualifier("nightlyMaintenanceJob")
    Job nightlyMaintenanceJob;

    @Autowired
    JdbcTemplate jdbc;

    TestDatabase db;
    long userId;

    long frozenHabit;
    long brokenHabit;
    long doneHabit;
    long newHabit;
    LocalDate march1 = LocalDate.of(2026, 3, 1);

    @BeforeEach
    void seed() {
        db = new TestDatabase(jdbc);
        db.truncateAll();
        userId = db.insertUser("batch@test.dev");

        frozenHabit = db.insertBinaryHabit(userId, "Avec gel", db.insertDailyRule(userId, march1), 5, 5, 1, 5);
        brokenHabit = db.insertBinaryHabit(userId, "Sans gel", db.insertDailyRule(userId, march1), 4, 10, 0, 4);
        doneHabit = db.insertBinaryHabit(userId, "Faite hier", db.insertDailyRule(userId, march1), 3, 3, 0, 3);
        db.insertHabitEntry(doneHabit, userId, YESTERDAY, "DONE");
        for (int day = 8; day <= 13; day++) {   // six jours de suite : un gel gagné, puis le 14 manqué
            db.insertHabitEntry(frozenHabit, userId, LocalDate.of(2026, 3, day), "DONE");
        }
        for (int day = 1; day <= 4; day++) {    // quatre jours puis plus rien : record de 4, streak cassé
            db.insertHabitEntry(brokenHabit, userId, LocalDate.of(2026, 3, day), "DONE");
        }
        newHabit = db.insertBinaryHabit(userId, "Créée aujourd'hui", db.insertDailyRule(userId, TODAY), 0, 0, 0, 0);
    }

    private JobExecution runJob() throws Exception {
        JobExecution execution = jobOperator.start(nightlyMaintenanceJob,
                new JobParametersBuilder().addLong("run.id", System.nanoTime()).toJobParameters());
        assertThat(execution.getStatus()).as("statut du job : %s", execution.getAllFailureExceptions()).isEqualTo(BatchStatus.COMPLETED);
        return execution;
    }

    private Map<String, Object> streakOf(long habitId) {
        return jdbc.queryForMap("SELECT current_streak, best_streak, streak_freeze_stock FROM habit WHERE id = ?", habitId);
    }

    private int entriesOf(long habitId, LocalDate date) {
        return db.count("SELECT count(*) FROM habit_entry WHERE habit_id = ? AND entry_date = ?", habitId, Date.valueOf(date));
    }

    private String entryOf(long habitId, LocalDate date) {
        return jdbc.queryForObject("SELECT status::text || '/' || source::text FROM habit_entry WHERE habit_id = ? AND entry_date = ?",
                String.class, habitId, Date.valueOf(date));
    }

    private long numericHabit(String goalType, String target) {
        long habit = db.insertBinaryHabit(userId, goalType, db.insertDailyRule(userId, march1), 2, 2, 0, 2);
        jdbc.update("UPDATE habit SET tracking_type = 'QUANTITATIVE', goal_type = ?, target_value = ?::numeric WHERE id = ?",
                goalType, target, habit);
        return habit;
    }

    private long weeklyHabit(int timesPerWeek) {
        long habit = db.insertBinaryHabit(userId, "Sport", db.insertDailyRule(userId, march1), 0, 0, 0, 0);
        jdbc.update("UPDATE habit SET times_per_week = ? WHERE id = ?", timesPerWeek, habit);
        return habit;
    }

    private long chosenDaysHabit(DayOfWeek... days) {
        return db.insertBinaryHabit(userId, "Jours choisis", db.insertWeeklyRule(userId, march1, days), 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------------------------------
    // Idempotence (critère "Fait quand")
    // ------------------------------------------------------------------------------------------

    @Test
    void runningTwiceDuplicatesNothing() throws Exception {
        runJob();
        int entriesAfterFirstRun = db.count("SELECT count(*) FROM habit_entry");
        int scoresAfterFirstRun = db.count("SELECT count(*) FROM daily_score");

        runJob();

        assertThat(db.count("SELECT count(*) FROM habit_entry")).isEqualTo(entriesAfterFirstRun);
        assertThat(db.count("SELECT count(*) FROM daily_score")).isEqualTo(scoresAfterFirstRun);
    }

    @Test
    void runningTwiceDoesNotReapplyStreakSideEffects() throws Exception {
        runJob();
        runJob();

        assertThat(streakOf(frozenHabit)).as("un seul gel consommé, pas deux")
                .containsEntry("current_streak", 6).containsEntry("streak_freeze_stock", 0);
        assertThat(streakOf(brokenHabit)).containsEntry("current_streak", 0).containsEntry("best_streak", 4);
        assertThat(entriesOf(frozenHabit, YESTERDAY)).isEqualTo(1);
        assertThat(entriesOf(brokenHabit, YESTERDAY)).isEqualTo(1);
    }

    // ------------------------------------------------------------------------------------------
    // Clôture des habitudes quotidiennes
    // ------------------------------------------------------------------------------------------

    @Test
    void missedDayWithFreezeInStockConsumesAFreeze() throws Exception {
        runJob();

        assertThat(streakOf(frozenHabit)).containsEntry("current_streak", 6).containsEntry("streak_freeze_stock", 0);
        assertThat(entryOf(frozenHabit, YESTERDAY)).isEqualTo("FROZEN/SYSTEM_FREEZE");
    }

    @Test
    void missedDayWithoutFreezeBreaksTheStreakButKeepsTheRecord() throws Exception {
        runJob();

        assertThat(streakOf(brokenHabit)).containsEntry("current_streak", 0).containsEntry("best_streak", 4);
        assertThat(entryOf(brokenHabit, YESTERDAY)).isEqualTo("MISSED/SYSTEM_MISSED");
    }

    @Test
    void habitDoneYesterdayIsLeftAlone() throws Exception {
        runJob();

        assertThat(streakOf(doneHabit)).containsEntry("current_streak", 1);
        assertThat(entriesOf(doneHabit, YESTERDAY)).isEqualTo(1);
    }

    @Test
    void habitThatDidNotExistYesterdayIsNotMissed() throws Exception {
        runJob();

        assertThat(entriesOf(newHabit, YESTERDAY)).isZero();
    }

    @Test
    void archivedHabitIsNotMissed() throws Exception {
        jdbc.update("INSERT INTO habit_archive_period (habit_id, archived_on) VALUES (?, ?)", brokenHabit, Date.valueOf(YESTERDAY));

        runJob();

        assertThat(entriesOf(brokenHabit, YESTERDAY)).isZero();
        assertThat(streakOf(brokenHabit)).containsEntry("current_streak", 4);
    }

    // ------------------------------------------------------------------------------------------
    // Objectifs chiffrés
    // ------------------------------------------------------------------------------------------

    @Test
    void limitWithoutEntryCountsAsASuccess() throws Exception {
        long limit = numericHabit("AT_MOST", "3");

        runJob();
        runJob();

        assertThat(streakOf(limit)).as("une seule fois, malgré deux passages").containsEntry("current_streak", 1);
        assertThat(entryOf(limit, YESTERDAY)).startsWith("DONE/");
    }

    @Test
    void targetWithoutEntryIsMissed() throws Exception {
        long target = numericHabit("AT_LEAST", "10");

        runJob();

        assertThat(streakOf(target)).containsEntry("current_streak", 0);
        assertThat(entryOf(target, YESTERDAY)).isEqualTo("MISSED/SYSTEM_MISSED");
    }

    @Test
    void valueBelowTheTargetClosesAsMissedOnce() throws Exception {
        long target = numericHabit("AT_LEAST", "10");
        db.insertHabitEntry(target, userId, YESTERDAY.minusDays(1), "DONE");
        db.insertHabitEntry(target, userId, YESTERDAY, "MISSED");

        runJob();
        runJob();

        assertThat(streakOf(target)).as("recalculé depuis l'historique : DONE puis MISSED")
                .containsEntry("current_streak", 0).containsEntry("best_streak", 1);
    }

    // ------------------------------------------------------------------------------------------
    // N fois par semaine (2026-03-15 est un dimanche, la semaine du 2 au 8 est terminée)
    // ------------------------------------------------------------------------------------------

    @Test
    void everyDoneDayOfAWeeklyHabitCounts() throws Exception {
        long sport = weeklyHabit(2);
        db.insertHabitEntry(sport, userId, LocalDate.of(2026, 3, 2), "DONE");
        db.insertHabitEntry(sport, userId, LocalDate.of(2026, 3, 5), "DONE");

        runJob();
        runJob();

        assertThat(streakOf(sport)).containsEntry("current_streak", 2).containsEntry("best_streak", 2);
    }

    @Test
    void aFailedWeekCostsOneFreezeOrResets() throws Exception {
        long sport = weeklyHabit(2);
        db.insertHabitEntry(sport, userId, LocalDate.of(2026, 3, 2), "DONE");   // 1 seule fois sur 2 : semaine ratée
        db.insertHabitEntry(sport, userId, LocalDate.of(2026, 3, 10), "DONE");  // semaine en cours : compte déjà pour 1
        long stalled = weeklyHabit(2);
        db.insertHabitEntry(stalled, userId, LocalDate.of(2026, 3, 2), "DONE");

        runJob();

        assertThat(streakOf(sport)).containsEntry("current_streak", 1).containsEntry("best_streak", 1);
        assertThat(streakOf(stalled)).containsEntry("current_streak", 0).containsEntry("best_streak", 1);
        assertThat(entriesOf(sport, YESTERDAY)).as("aucune ligne système pour une habitude hebdomadaire").isZero();
    }

    // ------------------------------------------------------------------------------------------
    // Jours choisis
    // ------------------------------------------------------------------------------------------

    @Test
    void habitOnChosenDaysGetsAStreak() throws Exception {
        long gym = chosenDaysHabit(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
        db.insertHabitEntry(gym, userId, LocalDate.of(2026, 3, 9), "DONE");
        db.insertHabitEntry(gym, userId, LocalDate.of(2026, 3, 11), "DONE");
        db.insertHabitEntry(gym, userId, LocalDate.of(2026, 3, 13), "DONE");

        runJob();

        assertThat(streakOf(gym)).containsEntry("current_streak", 3).containsEntry("best_streak", 3);
    }

    @Test
    void missedChosenDayWritesAMissedLine() throws Exception {
        long saturdays = chosenDaysHabit(DayOfWeek.SATURDAY);
        db.insertHabitEntry(saturdays, userId, LocalDate.of(2026, 3, 7), "DONE");

        runJob();

        assertThat(entryOf(saturdays, YESTERDAY)).isEqualTo("MISSED/SYSTEM_MISSED");
        assertThat(streakOf(saturdays)).containsEntry("current_streak", 0).containsEntry("best_streak", 1);
    }

    @Test
    void missedChosenDayWithAFreezeWritesAFrozenLine() throws Exception {
        long sixDays = chosenDaysHabit(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY);
        for (LocalDate day = LocalDate.of(2026, 3, 2); day.isBefore(YESTERDAY); day = day.plusDays(1)) {
            if (day.getDayOfWeek() != DayOfWeek.SUNDAY) {
                db.insertHabitEntry(sixDays, userId, day, "DONE");   // six jours réussis gagnent un gel
            }
        }

        jdbc.update("UPDATE habit SET streak_freeze_stock = 1 WHERE id = ?", sixDays);   // le stock tel que la veille l'a laissé

        runJob();

        assertThat(entryOf(sixDays, YESTERDAY)).isEqualTo("FROZEN/SYSTEM_FREEZE");
        assertThat(streakOf(sixDays)).containsEntry("current_streak", 11).containsEntry("streak_freeze_stock", 0);
    }

    @Test
    void rerunningTheJobKeepsTheSameStreak() throws Exception {
        long saturdays = chosenDaysHabit(DayOfWeek.SATURDAY);
        db.insertHabitEntry(saturdays, userId, LocalDate.of(2026, 3, 7), "DONE");

        runJob();
        Map<String, Object> afterFirstRun = streakOf(saturdays);
        runJob();

        assertThat(streakOf(saturdays)).isEqualTo(afterFirstRun);
        assertThat(streakOf(frozenHabit)).containsEntry("current_streak", 6).containsEntry("streak_freeze_stock", 0);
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
