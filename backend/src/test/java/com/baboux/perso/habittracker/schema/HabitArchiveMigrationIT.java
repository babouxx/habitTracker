package com.baboux.perso.habittracker.schema;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Reprise de migration : une habitude en pause avant V14 devient archivée, sur un schéma à part pour ne pas toucher aux autres tests. */
class HabitArchiveMigrationIT extends AbstractPostgresIT {

    private static final String SCHEMA = "migration_v14";

    private static Flyway flyway(String target) {
        return Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas(SCHEMA)
                .defaultSchema(SCHEMA)
                .target(target)
                .load();
    }

    @Test
    void pausedHabitBecomesArchivedAndIsActiveIsDropped() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas(SCHEMA).cleanDisabled(false).load().clean();
        flyway("13").migrate();

        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                POSTGRES.getJdbcUrl() + "&currentSchema=" + SCHEMA, POSTGRES.getUsername(), POSTGRES.getPassword()));
        long user = jdbc.queryForObject(
                "INSERT INTO app_user (email, password_hash) VALUES ('migration@test.dev', 'x') RETURNING id", Long.class);
        long paused = jdbc.queryForObject(
                "INSERT INTO habit (user_id, name, tracking_type, is_active) VALUES (?, 'En pause', 'BINARY', false) RETURNING id",
                Long.class, user);
        long active = jdbc.queryForObject(
                "INSERT INTO habit (user_id, name, tracking_type) VALUES (?, 'Active', 'BINARY') RETURNING id", Long.class, user);

        flyway("14").migrate();

        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM habit_archive_period WHERE habit_id = ? AND restored_on IS NULL", Integer.class, paused))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM habit_archive_period WHERE habit_id = ?", Integer.class, paused))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM habit_archive_period WHERE habit_id = ?", Integer.class, active))
                .isZero();
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema = ? AND table_name = 'habit' AND column_name = 'is_active'""", Integer.class, SCHEMA))
                .isZero();
    }
}
