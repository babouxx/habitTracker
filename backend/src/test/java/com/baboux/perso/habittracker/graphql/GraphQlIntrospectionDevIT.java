package com.baboux.perso.habittracker.graphql;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.AuthSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tâche 3.1 — pendant de {@link GraphQlHardeningIT} : en profil {@code dev}, l'introspection reste disponible
 * (GraphiQL, génération de types côté mobile). Le profil {@code test} est placé après {@code dev}
 * pour garder la config de test prioritaire.
 */
@IntegrationTest
@ActiveProfiles({"dev", "test"})
class GraphQlIntrospectionDevIT extends AbstractPostgresIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void introspectionIsEnabledInDevProfile() throws Exception {
        new TestDatabase(jdbc).truncateAll();
        String token = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "dev@test.dev"));

        var response = new GraphQlSupport(mvc).execute("{ __schema { queryType { name } } }", token).assertNoErrors();

        assertThat(response.<String>path("$.data.__schema.queryType.name")).isEqualTo("Query");
    }
}
