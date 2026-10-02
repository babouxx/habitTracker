package com.baboux.perso.habittracker.graphql;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.AuthSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Tâche 3.1 — durcissement GraphQL (plan §5 et §8) :
 * profondeur max 8-10, complexité max ~200, introspection désactivée hors profil {@code dev}.
 *
 * <p>La profondeur est testée via le cycle {@code Task.subtasks -> Subtask.task -> Task.subtasks ...}
 * (d'où le champ {@code Subtask.task} dans le contrat de schéma).
 */
@IntegrationTest
class GraphQlHardeningIT extends AbstractPostgresIT {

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
        token = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "hardening@test.dev"));
    }

    /** tasks > edges > node > (subtasks > task) x N > id */
    private static String nestedQuery(int subtaskTaskCycles) {
        String open = " subtasks { task {".repeat(subtaskTaskCycles);
        String close = " } }".repeat(subtaskTaskCycles);
        return "{ tasks(first: 1) { edges { node {" + open + " id" + close + " } } } }";
    }

    @Test
    void reasonablyNestedQueryIsAccepted() throws Exception {
        // profondeur 6 : tasks > edges > node > subtasks > task > id
        graphQl.execute(nestedQuery(1), token).assertNoErrors();
    }

    @Test
    void tooDeepQueryIsRejected() throws Exception {
        // profondeur 3 + 2*6 + 1 = 16, bien au-delà de la limite 8-10
        graphQl.execute(nestedQuery(6), token).assertRejected();
    }

    @Test
    void tooComplexQueryIsRejected() throws Exception {
        // 60 alias x 8 champs = ~480 points de complexité, profondeur seulement 4
        String query = IntStream.range(0, 60)
                .mapToObj(i -> "a" + i + ": tasks(first: 10) { edges { node { id title description priority status } } }")
                .collect(Collectors.joining(" ", "{ ", " }"));

        graphQl.execute(query, token).assertRejected();
    }

    @Test
    void introspectionIsDisabledOutsideDevProfile() throws Exception {
        graphQl.execute("{ __schema { queryType { name } } }", token).assertRejected();
    }
}
