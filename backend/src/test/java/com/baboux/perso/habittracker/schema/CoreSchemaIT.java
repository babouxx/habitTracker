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
 * Tâche 1.2 — entités JPA de base + migrations Flyway.
 *
 * <p>Le simple fait que ce contexte démarre prouve deux choses :
 * les migrations Flyway s'appliquent sur un PostgreSQL 17 vierge, et {@code ddl-auto=validate}
 * ne trouve aucun écart entre tes entités et le schéma.
 * Les tests ci-dessous vérifient ensuite les points structurants du plan §4.2 / §4.3.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CoreSchemaIT extends AbstractPostgresIT {

    @Autowired
    DataSource dataSource;

    JdbcTemplate jdbc;
    TestDatabase db;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(dataSource);
        db = new TestDatabase(jdbc);
    }

    @Test
    void flywayMigrationsAllSucceeded() {
        assertThat(db.count("SELECT count(*) FROM flyway_schema_history WHERE success")).isPositive();
        assertThat(db.count("SELECT count(*) FROM flyway_schema_history WHERE NOT success")).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"app_user", "category", "tag", "task_tag", "recurrence_rule", "task", "subtask", "task_occurrence"})
    void coreTableExists(String table) {
        assertThat(db.count("SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name = ?", table))
                .as("table %s", table).isEqualTo(1);
    }

    /** Plan §4.2 : BIGINT GENERATED ALWAYS AS IDENTITY, pas d'UUID ni de SERIAL. */
    @ParameterizedTest
    @ValueSource(strings = {"app_user", "category", "tag", "recurrence_rule", "task", "subtask", "task_occurrence"})
    void primaryKeyIsBigintIdentity(String table) {
        List<String> column = jdbc.queryForList("""
                SELECT data_type || '/' || is_identity || '/' || coalesce(identity_generation, '')
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = 'id'""", String.class, table);

        assertThat(column).as("colonne %s.id", table).containsExactly("bigint/YES/ALWAYS");
    }

    /** Principe §2.5 : chaque entité métier porte un user_id obligatoire, même en mono-utilisateur. */
    @ParameterizedTest
    @ValueSource(strings = {"category", "tag", "recurrence_rule", "task", "task_occurrence"})
    void businessTablesHaveMandatoryUserId(String table) {
        List<String> nullable = jdbc.queryForList("""
                SELECT is_nullable FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ? AND column_name = 'user_id'""", String.class, table);

        assertThat(nullable).as("%s.user_id", table).containsExactly("NO");
    }

    /** Plan §12.3 : PENDING/DONE/MISSED/SKIPPED, et surtout pas de POSTPONED (règle de non-report). */
    @Test
    void occurrenceStatusEnumHasNoPostponedValue() {
        List<String> values = jdbc.queryForList(
                "SELECT unnest(enum_range(NULL::occurrence_status))::text", String.class);

        assertThat(values).containsExactlyInAnyOrder("PENDING", "DONE", "MISSED", "SKIPPED");
    }

    @Test
    void recurrenceTypeEnumMatchesPlan() {
        List<String> values = jdbc.queryForList(
                "SELECT unnest(enum_range(NULL::recurrence_type))::text", String.class);

        assertThat(values).containsExactlyInAnyOrder("DAILY", "WEEKLY", "MONTHLY", "CUSTOM");
    }

    /** V9 : une règle ne porte que les champs de son type, sinon toDomain() planterait à la lecture. */
    @ParameterizedTest
    @ValueSource(strings = {
            "'DAILY', NULL, '{1}', NULL, NULL, NULL",       // DAILY avec des jours
            "'WEEKLY', NULL, NULL, NULL, NULL, NULL",       // WEEKLY sans jour
            "'WEEKLY', NULL, '{}', NULL, NULL, NULL",       // WEEKLY avec tableau vide
            "'WEEKLY', NULL, '{0,8}', NULL, NULL, NULL",    // jours hors ISO 1..7
            "'WEEKLY', NULL, '{1,NULL}', NULL, NULL, NULL", // élément NULL
            "'MONTHLY', NULL, NULL, NULL, NULL, NULL",      // ni jour fixe ni "Ne jour"
            "'MONTHLY', NULL, NULL, 15, 2, 2",              // les deux à la fois
            "'MONTHLY', NULL, NULL, NULL, 2, NULL",         // "Ne jour" incomplet
            "'CUSTOM', NULL, NULL, NULL, NULL, NULL",       // CUSTOM sans intervalle
            "'CUSTOM', 3, NULL, 15, NULL, NULL"             // CUSTOM avec un champ MONTHLY
    })
    void recurrenceRuleRejectsFieldsInconsistentWithType(String values) {
        long user = db.insertUser("rule-check@test.dev");
        String insert = """
                INSERT INTO recurrence_rule (type, interval_days, days_of_week, month_day, month_week_ordinal,
                                             month_week_day, user_id, start_date)
                VALUES (%s, ?, DATE '2026-01-01')""".formatted(values);

        assertThatThrownBy(() -> jdbc.update(insert, user)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "'DAILY', NULL, NULL, NULL, NULL, NULL",
            "'WEEKLY', NULL, '{1,3,5}', NULL, NULL, NULL",
            "'MONTHLY', NULL, NULL, 31, NULL, NULL",
            "'MONTHLY', NULL, NULL, NULL, 5, 1",
            "'CUSTOM', 3, NULL, NULL, NULL, NULL"
    })
    void recurrenceRuleAcceptsFieldsMatchingType(String values) {
        long user = db.insertUser("rule-ok@test.dev");

        assertThat(jdbc.update("""
                INSERT INTO recurrence_rule (type, interval_days, days_of_week, month_day, month_week_ordinal,
                                             month_week_day, user_id, start_date)
                VALUES (%s, ?, DATE '2026-01-01')""".formatted(values), user)).isEqualTo(1);
    }

    @Test
    void newOccurrenceDefaultsToPending() {
        long user = db.insertUser("schema@test.dev");
        long rule = db.insertDailyRule(user, LocalDate.of(2026, 1, 1));
        long task = db.insertTask(user, "Sport", rule);
        jdbc.update("INSERT INTO task_occurrence (task_id, user_id, occurrence_date) VALUES (?, ?, DATE '2026-01-01')", task, user);

        assertThat(jdbc.queryForObject("SELECT status::text FROM task_occurrence WHERE task_id = ?", String.class, task))
                .isEqualTo("PENDING");
    }

    /** Pierre angulaire de l'idempotence du batch (plan §4.4 et §6). */
    @Test
    void sameTaskCannotHaveTwoOccurrencesOnTheSameDate() {
        long user = db.insertUser("unique@test.dev");
        long rule = db.insertDailyRule(user, LocalDate.of(2026, 1, 1));
        long task = db.insertTask(user, "Lecture", rule);
        db.insertOccurrence(task, user, rule, LocalDate.of(2026, 1, 1), "PENDING");

        assertThatThrownBy(() -> db.insertOccurrence(task, user, rule, LocalDate.of(2026, 1, 1), "DONE"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onConflictDoNothingIsANoOpOnDuplicateOccurrence() {
        long user = db.insertUser("conflict@test.dev");
        long rule = db.insertDailyRule(user, LocalDate.of(2026, 1, 1));
        long task = db.insertTask(user, "Méditation", rule);
        String insert = """
                INSERT INTO task_occurrence (task_id, user_id, recurrence_rule_id, occurrence_date)
                VALUES (?, ?, ?, DATE '2026-01-02')
                ON CONFLICT (task_id, occurrence_date) DO NOTHING""";

        assertThat(jdbc.update(insert, task, user, rule)).isEqualTo(1);
        assertThat(jdbc.update(insert, task, user, rule)).isZero();
    }

    @Test
    void categoryNameIsUniquePerUserOnly() {
        long alice = db.insertUser("alice@test.dev");
        long bob = db.insertUser("bob@test.dev");
        String insert = "INSERT INTO category (user_id, name, color) VALUES (?, 'Sport', '#ff0000')";

        jdbc.update(insert, alice);
        jdbc.update(insert, bob); // même nom, autre utilisateur : autorisé

        assertThatThrownBy(() -> jdbc.update(insert, alice)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void userEmailIsUniqueAndCaseInsensitive() {
        db.insertUser("Someone@Test.dev");

        assertThatThrownBy(() -> db.insertUser("someone@test.dev"))
                .as("email CITEXT : la casse ne doit pas permettre un doublon")
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingATaskCascadesToSubtasksAndOccurrences() {
        long user = db.insertUser("cascade@test.dev");
        long rule = db.insertDailyRule(user, LocalDate.of(2026, 1, 1));
        long task = db.insertTask(user, "Ranger", rule);
        jdbc.update("INSERT INTO subtask (task_id, title) VALUES (?, 'Bureau')", task);
        db.insertOccurrence(task, user, rule, LocalDate.of(2026, 1, 1), "DONE");

        jdbc.update("DELETE FROM task WHERE id = ?", task);

        assertThat(db.count("SELECT count(*) FROM subtask WHERE task_id = ?", task)).isZero();
        assertThat(db.count("SELECT count(*) FROM task_occurrence WHERE task_id = ?", task)).isZero();
    }
}
