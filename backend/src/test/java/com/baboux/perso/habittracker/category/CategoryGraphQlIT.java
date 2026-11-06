package com.baboux.perso.habittracker.category;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.AuthSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.TestDatabase;
import com.baboux.perso.habittracker.task.GlobalId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static com.baboux.perso.habittracker.support.FixedClockConfig.TODAY;
import static org.assertj.core.api.Assertions.assertThat;

/** Suppression des catégories et des tags, et compteur d'usage. */
@IntegrationTest
class CategoryGraphQlIT extends AbstractPostgresIT {

    private static final String DELETE_CATEGORY = "mutation($id: ID!) { deleteCategory(id: $id) }";
    private static final String DELETE_TAG = "mutation($id: ID!) { deleteTag(id: $id) }";
    private static final String USAGE = "{ categories { name usageCount } tags { name usageCount } }";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    GraphQlSupport graphQl;
    TestDatabase db;
    String token;
    long userId;

    @BeforeEach
    void setUp() throws Exception {
        db = new TestDatabase(jdbc);
        db.truncateAll();
        graphQl = new GraphQlSupport(mvc);
        token = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "cat@test.dev"));
        userId = jdbc.queryForObject("SELECT id FROM app_user WHERE email = 'cat@test.dev'", Long.class);
    }

    private long category(long owner, String name) {
        return jdbc.queryForObject("INSERT INTO category (user_id, name, color) VALUES (?, ?, '#112233') RETURNING id",
                Long.class, owner, name);
    }

    private long tag(long owner, String name) {
        return jdbc.queryForObject("INSERT INTO tag (user_id, name, color) VALUES (?, ?, '#112233') RETURNING id",
                Long.class, owner, name);
    }

    private long taskIn(long categoryId, String title) {
        long id = db.insertTask(userId, title);
        jdbc.update("UPDATE task SET category_id = ? WHERE id = ?", categoryId, id);
        return id;
    }

    private long habitIn(long categoryId, String name) {
        long id = db.insertBinaryHabit(userId, name, db.insertDailyRule(userId, TODAY.minusDays(10)), 0, 0, 0, 0);
        jdbc.update("UPDATE habit SET category_id = ? WHERE id = ?", categoryId, id);
        return id;
    }

    private void tagTask(long taskId, long tagId) {
        jdbc.update("INSERT INTO task_tag (task_id, tag_id) VALUES (?, ?)", taskId, tagId);
    }

    private GraphQlSupport.Response delete(String mutation, String type, long id) throws Exception {
        return graphQl.execute(mutation, Map.of("id", GlobalId.encode(type, id)), token);
    }

    @Test
    void deletingACategoryKeepsItsTasksAndHabits() throws Exception {
        long category = category(userId, "Sport");
        long task = taskIn(category, "Courir");
        long habit = habitIn(category, "Étirements");

        Boolean deleted = delete(DELETE_CATEGORY, "Category", category).assertNoErrors().path("$.data.deleteCategory");

        assertThat(deleted).isTrue();
        assertThat(db.count("SELECT count(*) FROM category")).isZero();
        assertThat(db.count("SELECT count(*) FROM task WHERE id = ? AND category_id IS NULL", task)).isEqualTo(1);
        assertThat(db.count("SELECT count(*) FROM habit WHERE id = ? AND category_id IS NULL", habit)).isEqualTo(1);
    }

    @Test
    void deletingATagRemovesItFromItsTasks() throws Exception {
        long tag = tag(userId, "urgent");
        long task = db.insertTask(userId, "Payer");
        tagTask(task, tag);

        Boolean deleted = delete(DELETE_TAG, "Tag", tag).assertNoErrors().path("$.data.deleteTag");

        assertThat(deleted).isTrue();
        assertThat(db.count("SELECT count(*) FROM tag")).isZero();
        assertThat(db.count("SELECT count(*) FROM task_tag")).isZero();
        assertThat(db.count("SELECT count(*) FROM task WHERE id = ?", task)).isEqualTo(1);
    }

    @Test
    void usageCountsTasksAndHabitsIncludingArchived() throws Exception {
        long category = category(userId, "Sport");
        category(userId, "Vide");
        taskIn(category, "Courir");
        long archivedHabit = habitIn(category, "Yoga");
        habitIn(category, "Marche");
        jdbc.update("INSERT INTO habit_archive_period (habit_id, archived_on) VALUES (?, ?)", archivedHabit, java.sql.Date.valueOf(TODAY));

        GraphQlSupport.Response response = graphQl.execute(USAGE, token).assertNoErrors();

        assertThat(response.<List<Integer>>path("$.data.categories[?(@.name=='Sport')].usageCount")).containsExactly(3);
        assertThat(response.<List<Integer>>path("$.data.categories[?(@.name=='Vide')].usageCount")).containsExactly(0);
    }

    @Test
    void usageIgnoresDeletedTasks() throws Exception {
        long category = category(userId, "Sport");
        taskIn(category, "Courir");
        long deletedTask = taskIn(category, "Supprimée");
        jdbc.update("UPDATE task SET archived_at = now() WHERE id = ?", deletedTask);

        GraphQlSupport.Response response = graphQl.execute(USAGE, token).assertNoErrors();

        assertThat(response.<List<Integer>>path("$.data.categories[*].usageCount")).containsExactly(1);
    }

    @Test
    void tagUsageCountsTasks() throws Exception {
        long used = tag(userId, "urgent");
        tag(userId, "inutile");
        tagTask(db.insertTask(userId, "A"), used);
        tagTask(db.insertTask(userId, "B"), used);

        GraphQlSupport.Response response = graphQl.execute(USAGE, token).assertNoErrors();

        assertThat(response.<List<Integer>>path("$.data.tags[?(@.name=='urgent')].usageCount")).containsExactly(2);
        assertThat(response.<List<Integer>>path("$.data.tags[?(@.name=='inutile')].usageCount")).containsExactly(0);
    }

    @Test
    void closedScoresDoNotChange() throws Exception {
        long category = category(userId, "Sport");
        taskIn(category, "Courir");
        db.insertDailyScore(userId, TODAY.minusDays(1), new BigDecimal("80.00"));
        jdbc.update("UPDATE daily_score SET category_breakdown = ?::jsonb", "{\"Sport\": 80}");
        Map<String, Object> before = jdbc.queryForMap("SELECT * FROM daily_score");

        delete(DELETE_CATEGORY, "Category", category).assertNoErrors();

        assertThat(jdbc.queryForMap("SELECT * FROM daily_score")).isEqualTo(before);
    }

    @Test
    void deletingAnotherUsersCategoryIsNotFound() throws Exception {
        long other = db.insertUser("other@test.dev");
        long category = category(other, "Privée");

        delete(DELETE_CATEGORY, "Category", category).assertErrorCode("NOT_FOUND");

        assertThat(db.count("SELECT count(*) FROM category WHERE id = ?", category)).isEqualTo(1);
    }

    @Test
    void deletingAnotherUsersTagIsNotFound() throws Exception {
        long other = db.insertUser("other@test.dev");
        long tag = tag(other, "privé");

        delete(DELETE_TAG, "Tag", tag).assertErrorCode("NOT_FOUND");

        assertThat(db.count("SELECT count(*) FROM tag WHERE id = ?", tag)).isEqualTo(1);
    }
}
