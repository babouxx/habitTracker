package com.baboux.perso.habittracker.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Jeu de données inséré en SQL brut, directement sur le schéma Flyway (plan §4.3).
 *
 * Volontairement indépendant des entités JPA : les tests d'intégration vérifient le comportement
 * observable (base, HTTP, GraphQL), pas la forme interne des classes. Tu peux donc nommer/structurer
 * tes entités comme tu veux, tant que le schéma SQL respecte le plan.
 */
public class TestDatabase {

    private final JdbcTemplate jdbc;

    public TestDatabase(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Vide toutes les données métier : tout pend à app_user via des FK, donc CASCADE suffit. */
    public void truncateAll() {
        jdbc.execute("TRUNCATE app_user RESTART IDENTITY CASCADE");
    }

    public long insertUser(String email) {
        return jdbc.queryForObject(
                "INSERT INTO app_user (email, password_hash) VALUES (?, '$2a$10$notARealHashNotARealHashNotARealHashNotARealHa') RETURNING id",
                Long.class, email);
    }

    // ---------- récurrence ----------

    public long insertDailyRule(long userId, LocalDate start) {
        return insertRule(userId, "DAILY", start, null, null, null, null, null, null);
    }

    /** days_of_week en numérotation ISO : lundi = 1 ... dimanche = 7 ({@link DayOfWeek#getValue()}). */
    public long insertWeeklyRule(long userId, LocalDate start, DayOfWeek... days) {
        String pgArray = Arrays.stream(days).map(d -> String.valueOf(d.getValue()))
                .collect(Collectors.joining(",", "{", "}"));
        return insertRule(userId, "WEEKLY", start, null, null, pgArray, null, null, null);
    }

    public long insertEveryNDaysRule(long userId, LocalDate start, int intervalDays) {
        return insertRule(userId, "CUSTOM", start, null, intervalDays, null, null, null, null);
    }

    public long insertDailyRuleEndingOn(long userId, LocalDate start, LocalDate end) {
        return insertRule(userId, "DAILY", start, end, null, null, null, null, null);
    }

    private long insertRule(long userId, String type, LocalDate start, LocalDate end, Integer intervalDays,
                            String daysOfWeek, Integer monthDay, Integer monthWeekOrdinal, Integer monthWeekDay) {
        return jdbc.queryForObject("""
                        INSERT INTO recurrence_rule (user_id, type, start_date, end_date, interval_days,
                                                     days_of_week, month_day, month_week_ordinal, month_week_day)
                        VALUES (?, ?::recurrence_type, ?, ?, ?, ?::smallint[], ?, ?, ?)
                        RETURNING id""",
                Long.class, userId, type, Date.valueOf(start), end == null ? null : Date.valueOf(end),
                intervalDays, daysOfWeek, monthDay, monthWeekOrdinal, monthWeekDay);
    }

    // ---------- tâches ----------

    public long insertTask(long userId, String title, Long recurrenceRuleId) {
        return jdbc.queryForObject(
                "INSERT INTO task (user_id, title, recurrence_rule_id) VALUES (?, ?, ?) RETURNING id",
                Long.class, userId, title, recurrenceRuleId);
    }

    public long insertOccurrence(long taskId, long userId, Long ruleId, LocalDate date, String status) {
        return jdbc.queryForObject("""
                        INSERT INTO task_occurrence (task_id, user_id, recurrence_rule_id, occurrence_date, status)
                        VALUES (?, ?, ?, ?, ?::occurrence_status)
                        RETURNING id""",
                Long.class, taskId, userId, ruleId, Date.valueOf(date), status);
    }

    // ---------- habitudes ----------

    public long insertBinaryHabit(long userId, String name, Long ruleId,
                                  int currentStreak, int bestStreak, int freezeStock, int daysSinceLastFreeze) {
        return jdbc.queryForObject("""
                        INSERT INTO habit (user_id, name, recurrence_rule_id, tracking_type,
                                           current_streak, best_streak, streak_freeze_stock, streak_days_since_last_freeze)
                        VALUES (?, ?, ?, 'BINARY', ?, ?, ?, ?)
                        RETURNING id""",
                Long.class, userId, name, ruleId, currentStreak, bestStreak, freezeStock, daysSinceLastFreeze);
    }

    public long insertHabitEntry(long habitId, long userId, LocalDate date, String status) {
        return jdbc.queryForObject("""
                        INSERT INTO habit_entry (habit_id, user_id, entry_date, status)
                        VALUES (?, ?, ?, ?::habit_entry_status)
                        RETURNING id""",
                Long.class, habitId, userId, Date.valueOf(date), status);
    }

    // ---------- score ----------

    public void insertDailyScore(long userId, LocalDate date, BigDecimal globalScore) {
        jdbc.update("INSERT INTO daily_score (user_id, score_date, global_score) VALUES (?, ?, ?)",
                userId, Date.valueOf(date), globalScore);
    }

    // ---------- lecture ----------

    public int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    public JdbcTemplate jdbc() {
        return jdbc;
    }
}
