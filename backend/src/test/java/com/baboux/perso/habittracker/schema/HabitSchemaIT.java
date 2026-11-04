package com.baboux.perso.habittracker.schema;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tâche 4.1 — entités {@code Habit} / {@code HabitEntry} + migrations, y compris les colonnes
 * dénormalisées du streak (plan §4.3 et §7). Le démarrage du contexte en {@code ddl-auto=validate}
 * vérifie déjà que tes entités collent au schéma.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class HabitSchemaIT extends AbstractPostgresIT {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 1);

    @Autowired
    DataSource dataSource;

    JdbcTemplate jdbc;
    TestDatabase db;
    long userId;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(dataSource);
        db = new TestDatabase(jdbc);
        userId = db.insertUser("habit-schema@test.dev");
    }

    @ParameterizedTest
    @ValueSource(strings = {"habit", "habit_entry", "habit_tag"})
    void habitTablesExist(String table) {
        assertThat(db.count("SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name = ?", table))
                .isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"current_streak", "best_streak", "streak_freeze_stock", "streak_days_since_last_freeze"})
    void streakColumnsAreMandatoryAndDefaultToZero(String column) {
        List<String> definition = jdbc.queryForList("""
                SELECT is_nullable || '/' || coalesce(column_default, '')
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'habit' AND column_name = ?""", String.class, column);

        assertThat(definition).as("habit.%s", column).containsExactly("NO/0");
    }

    @Test
    void newHabitStartsWithAnEmptyStreak() {
        long habit = jdbc.queryForObject(
                "INSERT INTO habit (user_id, name, tracking_type) VALUES (?, 'Lire', 'BINARY') RETURNING id", Long.class, userId);

        assertThat(jdbc.queryForMap("""
                SELECT current_streak, best_streak, streak_freeze_stock, streak_days_since_last_freeze, is_active
                FROM habit WHERE id = ?""", habit))
                .containsEntry("current_streak", 0)
                .containsEntry("best_streak", 0)
                .containsEntry("is_active", true);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 3})
    void freezeStockIsCappedBetween0And2(int stock) {
        assertThatThrownBy(() -> db.insertBinaryHabit(userId, "Sport", null, 0, 0, stock, 0))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void freezeStockOf2IsAllowed() {
        db.insertBinaryHabit(userId, "Sport", null, 12, 12, 2, 0);

        assertThat(db.count("SELECT count(*) FROM habit WHERE streak_freeze_stock = 2")).isEqualTo(1);
    }

    @Test
    void oneEntryPerHabitPerDay() {
        long habit = db.insertBinaryHabit(userId, "Méditer", null, 0, 0, 0, 0);
        db.insertHabitEntry(habit, userId, DAY, "DONE");

        assertThatThrownBy(() -> db.insertHabitEntry(habit, userId, DAY, "MISSED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void entryStatusEnumMatchesPlan() {
        assertThat(jdbc.queryForList("SELECT unnest(enum_range(NULL::habit_entry_status))::text", String.class))
                .containsExactlyInAnyOrder("DONE", "MISSED", "SKIPPED", "FROZEN");
    }

    @Test
    void entrySourceEnumMatchesPlanAndDefaultsToUser() {
        assertThat(jdbc.queryForList("SELECT unnest(enum_range(NULL::habit_entry_source))::text", String.class))
                .containsExactlyInAnyOrder("USER", "SYSTEM_MISSED", "SYSTEM_FREEZE");

        long habit = db.insertBinaryHabit(userId, "Eau", null, 0, 0, 0, 0);
        long entry = db.insertHabitEntry(habit, userId, DAY, "DONE");
        assertThat(jdbc.queryForObject("SELECT source::text FROM habit_entry WHERE id = ?", String.class, entry)).isEqualTo("USER");
    }

    @Test
    void trackingTypeEnumMatchesPlan() {
        assertThat(jdbc.queryForList("SELECT unnest(enum_range(NULL::habit_tracking_type))::text", String.class))
                .containsExactlyInAnyOrder("BINARY", "QUANTITATIVE", "SCALE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"habit", "habit_entry"})
    void habitTablesHaveMandatoryUserId(String table) {
        assertThat(jdbc.queryForList("""
                SELECT is_nullable FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = 'user_id'""", String.class, table))
                .containsExactly("NO");
    }
}
