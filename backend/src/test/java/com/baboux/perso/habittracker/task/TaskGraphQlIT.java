package com.baboux.perso.habittracker.task;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.AuthSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport;
import com.baboux.perso.habittracker.support.GraphQlSupport.Response;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tâche 3.1 — schéma GraphQL + resolvers Task / Subtask / Category / Tag.
 *
 * <p>Tests "boîte noire" sur {@code POST /graphql} : ils ne dépendent que du schéma, pas du nom
 * de tes resolvers ni de tes services. Un cas nominal + au moins un cas d'erreur par query/mutation.
 *
 * <p>Contrat de schéma attendu (extraits, dans {@code src/main/resources/graphql/*.graphqls}) :
 * <pre>
 * scalar Date        # "2026-03-15"
 * scalar DateTime    # ISO-8601
 * enum Priority { LOW MEDIUM HIGH URGENT }
 * enum TaskStatus { TODO IN_PROGRESS DONE CANCELLED }
 * enum DueKind { EXACT END_OF_MONTH END_OF_YEAR }
 *
 * type Task { id: ID!  title: String!  description: String  priority: Priority!  status: TaskStatus!
 *             dueAt: DateTime  dueKind: DueKind!  remindAt: DateTime  category: Category  tags: [Tag!]!  subtasks: [Subtask!]! }
 * type Subtask { id: ID!  title: String!  done: Boolean!  position: Int!  task: Task! }
 * type Category { id: ID!  name: String!  color: String! }
 * type Tag { id: ID!  name: String!  color: String! }
 * type TaskConnection { edges: [TaskEdge!]!  pageInfo: PageInfo! }
 * type TaskEdge { node: Task!  cursor: String! }
 * type PageInfo { hasNextPage: Boolean!  hasPreviousPage: Boolean!  startCursor: String  endCursor: String }
 *
 * input CreateTaskInput { title: String!  description: String  priority: Priority  dueAt: DateTime  dueKind: DueKind
 *                         remindAt: DateTime  categoryId: ID  tagIds: [ID!] }
 * input UpdateTaskInput { title: String  description: String  priority: Priority  status: TaskStatus  dueAt: DateTime
 *                         dueKind: DueKind  remindAt: DateTime  categoryId: ID }
 * input CreateCategoryInput { name: String!  color: String! }
 * input CreateTagInput { name: String!  color: String! }
 *
 * type Query    { task(id: ID!): Task   tasks(first: Int, after: String): TaskConnection!
 *                 categories: [Category!]!   tags: [Tag!]! }
 * type Mutation { createTask(input: CreateTaskInput!): Task!   updateTask(id: ID!, input: UpdateTaskInput!): Task!
 *                 deleteTask(id: ID!): Boolean!   addSubtask(taskId: ID!, title: String!): Subtask!
 *                 toggleSubtask(id: ID!): Subtask!   createCategory(input: CreateCategoryInput!): Category!
 *                 createTag(input: CreateTagInput!): Tag! }
 * </pre>
 * Erreurs : {@code extensions.code} = NOT_FOUND / VALIDATION / UNAUTHENTICATED / FORBIDDEN (plan §5).
 * La ressource d'un autre utilisateur répond NOT_FOUND (on ne révèle pas qu'elle existe).
 */
@IntegrationTest
class TaskGraphQlIT extends AbstractPostgresIT {

    private static final String CREATE_TASK = """
            mutation($input: CreateTaskInput!) {
              createTask(input: $input) { id title description priority status category { id name } tags { name } subtasks { id } }
            }""";

    private static final String GET_TASK = """
            query($id: ID!) { task(id: $id) { id title priority status subtasks { id title done position } } }""";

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
        token = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "tasks@test.dev"));
    }

    private Response createTask(Map<String, Object> input, String bearer) throws Exception {
        return graphQl.execute(CREATE_TASK, Map.of("input", input), bearer);
    }

    private String createTaskId(String title) throws Exception {
        return createTask(Map.of("title", title), token).assertNoErrors().path("$.data.createTask.id");
    }

    @Nested
    class CreateTask {

        @Test
        void createsATaskWithDefaults() throws Exception {
            Response response = createTask(Map.of("title", "Faire les courses"), token).assertNoErrors();

            assertThat(response.<String>path("$.data.createTask.title")).isEqualTo("Faire les courses");
            assertThat(response.<String>path("$.data.createTask.priority")).isEqualTo("MEDIUM");
            assertThat(response.<String>path("$.data.createTask.status")).isEqualTo("TODO");
            assertThat(response.<List<Object>>path("$.data.createTask.subtasks")).isEmpty();
        }

        /** Plan §4.2 : l'id exposé est opaque, pas la PK brute (non-énumérable). */
        @Test
        void exposedIdIsOpaque() throws Exception {
            String id = createTaskId("Id opaque");

            assertThat(id).doesNotMatch("\\d+");
        }

        @Test
        void attachesCategoryAndTags() throws Exception {
            String categoryId = graphQl.execute("""
                            mutation { createCategory(input: { name: "Sport", color: "#22aa22" }) { id } }""", token)
                    .assertNoErrors().path("$.data.createCategory.id");
            String tagId = graphQl.execute("""
                            mutation { createTag(input: { name: "dehors", color: "#0000ff" }) { id } }""", token)
                    .assertNoErrors().path("$.data.createTag.id");

            Response response = createTask(Map.of("title", "Courir", "categoryId", categoryId, "tagIds", List.of(tagId)), token)
                    .assertNoErrors();

            assertThat(response.<String>path("$.data.createTask.category.name")).isEqualTo("Sport");
            assertThat(response.<List<String>>path("$.data.createTask.tags[*].name")).containsExactly("dehors");
        }

        @Test
        void blankTitleIsAValidationError() throws Exception {
            createTask(Map.of("title", "   "), token).assertErrorCode("VALIDATION");
        }

        @Test
        void anotherUsersCategoryIsNotFound() throws Exception {
            String other = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "autre@test.dev"));
            String foreignCategoryId = graphQl.execute("""
                            mutation { createCategory(input: { name: "Pas à toi", color: "#000000" }) { id } }""", other)
                    .assertNoErrors().path("$.data.createCategory.id");

            createTask(Map.of("title", "Orpheline", "categoryId", foreignCategoryId), token).assertErrorCode("NOT_FOUND");
        }

        @Test
        void requiresAuthentication() throws Exception {
            createTask(Map.of("title", "Anonyme"), null).assertUnauthenticated();
        }
    }

    @Nested
    class ReadTask {

        @Test
        void returnsTheTask() throws Exception {
            String id = createTaskId("Lire");

            Response response = graphQl.execute(GET_TASK, Map.of("id", id), token).assertNoErrors();

            assertThat(response.<String>path("$.data.task.id")).isEqualTo(id);
            assertThat(response.<String>path("$.data.task.title")).isEqualTo("Lire");
        }

        @Test
        void unknownIdIsNotFoundWithoutLeakingInternals() throws Exception {
            String id = createTaskId("Temporaire");
            graphQl.execute("mutation($id: ID!) { deleteTask(id: $id) }", Map.of("id", id), token).assertNoErrors();

            Response response = graphQl.execute(GET_TASK, Map.of("id", id), token).assertErrorCode("NOT_FOUND");

            assertThat(response.body()).doesNotContain("Exception").doesNotContain("at com.");
        }

        @Test
        void anotherUsersTaskIsNotFound() throws Exception {
            String id = createTaskId("Privée");
            String intruder = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "intrus@test.dev"));

            graphQl.execute(GET_TASK, Map.of("id", id), intruder).assertErrorCode("NOT_FOUND");
        }

        @Test
        void requiresAuthentication() throws Exception {
            String id = createTaskId("Secrète");

            graphQl.execute(GET_TASK, Map.of("id", id), null).assertUnauthenticated();
        }
    }

    @Nested
    class ListTasks {

        private static final String LIST = """
                query($first: Int, $after: String) {
                  tasks(first: $first, after: $after) { edges { cursor node { title } } pageInfo { hasNextPage endCursor } }
                }""";

        @Test
        void paginatesRelayStyle() throws Exception {
            createTaskId("Une");
            createTaskId("Deux");
            createTaskId("Trois");

            Response page1 = graphQl.execute(LIST, Map.of("first", 2), token).assertNoErrors();
            assertThat(page1.<List<String>>path("$.data.tasks.edges[*].node.title")).hasSize(2);
            assertThat(page1.<Boolean>path("$.data.tasks.pageInfo.hasNextPage")).isTrue();

            Map<String, Object> next = new HashMap<>();
            next.put("first", 2);
            next.put("after", page1.path("$.data.tasks.pageInfo.endCursor"));
            Response page2 = graphQl.execute(LIST, next, token).assertNoErrors();
            assertThat(page2.<List<String>>path("$.data.tasks.edges[*].node.title")).hasSize(1);
            assertThat(page2.<Boolean>path("$.data.tasks.pageInfo.hasNextPage")).isFalse();

            List<String> all = new java.util.ArrayList<>(page1.path("$.data.tasks.edges[*].node.title"));
            all.addAll(page2.path("$.data.tasks.edges[*].node.title"));
            assertThat(all).containsExactlyInAnyOrder("Une", "Deux", "Trois");
        }

        @Test
        void onlyListsTheCurrentUsersTasks() throws Exception {
            createTaskId("À moi");
            String other = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "autre@test.dev"));
            createTask(Map.of("title", "À l'autre"), other).assertNoErrors();

            Response response = graphQl.execute(LIST, Map.of("first", 10), token).assertNoErrors();

            assertThat(response.<List<String>>path("$.data.tasks.edges[*].node.title")).containsExactly("À moi");
        }

        @Test
        void negativePageSizeIsAValidationError() throws Exception {
            graphQl.execute(LIST, Map.of("first", -1), token).assertErrorCode("VALIDATION");
        }
    }

    @Nested
    class UpdateTask {

        private static final String UPDATE = """
                mutation($id: ID!, $input: UpdateTaskInput!) { updateTask(id: $id, input: $input) { id title priority status } }""";

        @Test
        void updatesOnlyProvidedFields() throws Exception {
            String id = createTaskId("Avant");

            Response response = graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("status", "DONE", "priority", "HIGH")), token)
                    .assertNoErrors();

            assertThat(response.<String>path("$.data.updateTask.title")).isEqualTo("Avant");
            assertThat(response.<String>path("$.data.updateTask.status")).isEqualTo("DONE");
            assertThat(response.<String>path("$.data.updateTask.priority")).isEqualTo("HIGH");
        }

        @Test
        void blankTitleIsAValidationError() throws Exception {
            String id = createTaskId("Titre");

            graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("title", "")), token).assertErrorCode("VALIDATION");
        }

        @Test
        void anotherUsersTaskIsNotFound() throws Exception {
            String id = createTaskId("Pas touche");
            String intruder = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "intrus@test.dev"));

            graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("title", "Piraté")), intruder).assertErrorCode("NOT_FOUND");
            assertThat(graphQl.execute(GET_TASK, Map.of("id", id), token).<String>path("$.data.task.title")).isEqualTo("Pas touche");
        }
    }

    @Nested
    class Tags {

        private static final String CREATE = """
                mutation($input: CreateTaskInput!) { createTask(input: $input) { id title tags { id name color } } }""";
        private static final String UPDATE = """
                mutation($id: ID!, $input: UpdateTaskInput!) { updateTask(id: $id, input: $input) { title tags { id name } } }""";

        private String createTagId(String name, String bearer) throws Exception {
            return graphQl.execute("mutation($input: CreateTagInput!) { createTag(input: $input) { id } }",
                    Map.of("input", Map.of("name", name, "color", "#000000")), bearer).assertNoErrors().path("$.data.createTag.id");
        }

        private Response create(Map<String, Object> input) throws Exception {
            return graphQl.execute(CREATE, Map.of("input", input), token);
        }

        private String taskWithTags(String... tagIds) throws Exception {
            return create(Map.of("title", "Base", "tagIds", List.of(tagIds))).assertNoErrors().path("$.data.createTask.id");
        }

        private Response update(String id, Map<String, Object> input, String bearer) throws Exception {
            return graphQl.execute(UPDATE, Map.of("id", id, "input", input), bearer);
        }

        @Test
        void createTaskReadsTagsFromTheTitle() throws Exception {
            Response response = create(Map.of("title", "Courir #sport #santé")).assertNoErrors();

            assertThat(response.<String>path("$.data.createTask.title")).isEqualTo("Courir");
            assertThat(response.<List<String>>path("$.data.createTask.tags[*].name")).containsExactlyInAnyOrder("sport", "santé");
        }

        @Test
        void aKnownTagIsReusedIgnoringCase() throws Exception {
            String existing = createTagId("santé", token);

            Response response = create(Map.of("title", "Courir #Santé")).assertNoErrors();

            assertThat(response.<List<String>>path("$.data.createTask.tags[*].id")).containsExactly(existing);
            assertThat(response.<List<String>>path("$.data.createTask.tags[*].name")).containsExactly("santé");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM tag", Integer.class)).isEqualTo(1);
        }

        @Test
        void anUnknownTagIsCreatedWithAPaletteColor() throws Exception {
            createTagId("ancien", token);

            Response response = create(Map.of("title", "Lire #roman #essai")).assertNoErrors();

            // Un tag existant décale la palette : les nouveaux prennent les rangs 1 et 2.
            assertThat(response.<List<String>>path("$.data.createTask.tags[?(@.name=='roman')].color")).containsExactly("#1F8A4C");
            assertThat(response.<List<String>>path("$.data.createTask.tags[?(@.name=='essai')].color")).containsExactly("#C2570C");
        }

        @Test
        void titleTagsAddToTagIds() throws Exception {
            String chosen = createTagId("choisi", token);

            Response response = create(Map.of("title", "Mixte #titre #choisi", "tagIds", List.of(chosen))).assertNoErrors();

            assertThat(response.<List<String>>path("$.data.createTask.tags[*].name")).containsExactlyInAnyOrder("choisi", "titre");
        }

        @Test
        void aTitleMadeOfTagsIsRefused() throws Exception {
            Response response = create(Map.of("title", "#sport")).assertErrorCode("VALIDATION");

            assertThat(response.<String>path("$.errors[0].message")).isEqualTo("Cette tâche n'a pas de titre");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM tag", Integer.class)).isZero();
        }

        @Test
        void updatingTheTitleDoesNotReadTags() throws Exception {
            String id = createTaskId("Avant");

            Response response = update(id, Map.of("title", "Après #sport"), token).assertNoErrors();

            assertThat(response.<String>path("$.data.updateTask.title")).isEqualTo("Après #sport");
            assertThat(response.<List<Object>>path("$.data.updateTask.tags")).isEmpty();
        }

        @Test
        void updateTaskReplacesTags() throws Exception {
            String old = createTagId("vieux", token);
            String fresh = createTagId("neuf", token);
            String id = taskWithTags(old);

            Response response = update(id, Map.of("tagIds", List.of(fresh)), token).assertNoErrors();

            assertThat(response.<List<String>>path("$.data.updateTask.tags[*].name")).containsExactly("neuf");
        }

        @Test
        void updateTaskWithEmptyTagIdsClearsThem() throws Exception {
            String id = taskWithTags(createTagId("a", token));

            Response response = update(id, Map.of("tagIds", List.of()), token).assertNoErrors();

            assertThat(response.<List<Object>>path("$.data.updateTask.tags")).isEmpty();
        }

        @Test
        void updateTaskWithoutTagIdsKeepsThem() throws Exception {
            String id = taskWithTags(createTagId("a", token));

            Response response = update(id, Map.of("priority", "HIGH"), token).assertNoErrors();

            assertThat(response.<List<String>>path("$.data.updateTask.tags[*].name")).containsExactly("a");
        }

        @Test
        void updateTaskRefusesAnotherUsersTag() throws Exception {
            String other = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "autre@test.dev"));
            String foreign = createTagId("etranger", other);
            String id = createTaskId("Mienne");

            update(id, Map.of("tagIds", List.of(foreign)), token).assertErrorCode("NOT_FOUND");
        }
    }

    @Nested
    class DeleteTask {

        private static final String DELETE = "mutation($id: ID!) { deleteTask(id: $id) }";

        /** Plan §4.3 : suppression douce (archived_at), l'historique n'est jamais détruit en cascade. */
        @Test
        void archivesTheTaskInsteadOfDeletingTheRow() throws Exception {
            String id = createTaskId("À archiver");

            assertThat(graphQl.execute(DELETE, Map.of("id", id), token).assertNoErrors().<Boolean>path("$.data.deleteTask")).isTrue();

            assertThat(jdbc.queryForObject("SELECT count(*) FROM task WHERE title = 'À archiver' AND archived_at IS NOT NULL", Integer.class))
                    .isEqualTo(1);
            graphQl.execute(GET_TASK, Map.of("id", id), token).assertErrorCode("NOT_FOUND");
        }

        @Test
        void unknownTaskIsNotFound() throws Exception {
            String id = createTaskId("Déjà partie");
            graphQl.execute(DELETE, Map.of("id", id), token).assertNoErrors();

            graphQl.execute(DELETE, Map.of("id", id), token).assertErrorCode("NOT_FOUND");
        }
    }

    @Nested
    class Subtasks {

        private static final String ADD = """
                mutation($taskId: ID!, $title: String!) { addSubtask(taskId: $taskId, title: $title) { id title done position task { id } } }""";
        private static final String TOGGLE = "mutation($id: ID!) { toggleSubtask(id: $id) { id done } }";

        @Test
        void addsSubtasksInOrder() throws Exception {
            String taskId = createTaskId("Déménager");

            Response first = graphQl.execute(ADD, Map.of("taskId", taskId, "title", "Cartons"), token).assertNoErrors();
            graphQl.execute(ADD, Map.of("taskId", taskId, "title", "Camion"), token).assertNoErrors();

            assertThat(first.<Boolean>path("$.data.addSubtask.done")).isFalse();
            assertThat(first.<String>path("$.data.addSubtask.task.id")).isEqualTo(taskId);
            Response task = graphQl.execute(GET_TASK, Map.of("id", taskId), token).assertNoErrors();
            assertThat(task.<List<String>>path("$.data.task.subtasks[*].title")).containsExactly("Cartons", "Camion");
        }

        @Test
        void toggleFlipsDoneBackAndForth() throws Exception {
            String taskId = createTaskId("Ménage");
            String subtaskId = graphQl.execute(ADD, Map.of("taskId", taskId, "title", "Cuisine"), token)
                    .assertNoErrors().path("$.data.addSubtask.id");

            assertThat(graphQl.execute(TOGGLE, Map.of("id", subtaskId), token).assertNoErrors().<Boolean>path("$.data.toggleSubtask.done")).isTrue();
            assertThat(graphQl.execute(TOGGLE, Map.of("id", subtaskId), token).assertNoErrors().<Boolean>path("$.data.toggleSubtask.done")).isFalse();
        }

        @Test
        void blankTitleIsAValidationError() throws Exception {
            String taskId = createTaskId("Vide");

            graphQl.execute(ADD, Map.of("taskId", taskId, "title", ""), token).assertErrorCode("VALIDATION");
        }

        @Test
        void cannotAddASubtaskToAnotherUsersTask() throws Exception {
            String taskId = createTaskId("Chez moi");
            String intruder = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "intrus@test.dev"));

            graphQl.execute(ADD, Map.of("taskId", taskId, "title", "Intrusion"), intruder).assertErrorCode("NOT_FOUND");
        }

        @Test
        void cannotToggleAnotherUsersSubtask() throws Exception {
            String taskId = createTaskId("Chez moi");
            String subtaskId = graphQl.execute(ADD, Map.of("taskId", taskId, "title", "Perso"), token)
                    .assertNoErrors().path("$.data.addSubtask.id");
            String intruder = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "intrus@test.dev"));

            graphQl.execute(TOGGLE, Map.of("id", subtaskId), intruder).assertErrorCode("NOT_FOUND");
        }
    }

    @Nested
    class DeadlinesAndReminders {

        private static final String CREATE = """
                mutation($input: CreateTaskInput!) { createTask(input: $input) { id dueAt dueKind remindAt } }""";
        private static final String UPDATE = """
                mutation($id: ID!, $input: UpdateTaskInput!) { updateTask(id: $id, input: $input) { dueAt dueKind remindAt } }""";

        @Test
        void endOfMonthGoesToTheLastInstantOfTheCurrentMonth() throws Exception {
            Response response = graphQl.execute(CREATE, Map.of("input", Map.of("title", "Impôts", "dueKind", "END_OF_MONTH")), token)
                    .assertNoErrors();

            assertThat(response.<String>path("$.data.createTask.dueKind")).isEqualTo("END_OF_MONTH");
            assertThat(response.<String>path("$.data.createTask.dueAt")).startsWith("2026-03-31T21:59:59");   // heure d'été à Paris
        }

        @Test
        void endOfYearUsesTheGivenDateAsReference() throws Exception {
            Response response = graphQl.execute(CREATE, Map.of("input",
                            Map.of("title", "Bilan", "dueKind", "END_OF_YEAR", "dueAt", "2027-02-01T12:00:00Z")), token)
                    .assertNoErrors();

            assertThat(response.<String>path("$.data.createTask.dueAt")).startsWith("2027-12-31T22:59:59");
        }

        @Test
        void reminderIsStoredAndCanBeCleared() throws Exception {
            String id = graphQl.execute(CREATE, Map.of("input", Map.of("title", "Appeler", "remindAt", "2026-03-20T08:00:00Z")), token)
                    .assertNoErrors().path("$.data.createTask.id");

            Map<String, Object> clear = new HashMap<>();
            clear.put("remindAt", null);
            Response cleared = graphQl.execute(UPDATE, Map.of("id", id, "input", clear), token).assertNoErrors();

            assertThat(cleared.<Object>path("$.data.updateTask.remindAt")).isNull();
        }

        @Test
        void omittedDeadlineIsLeftUnchanged() throws Exception {
            String id = graphQl.execute(CREATE, Map.of("input", Map.of("title", "Garder", "dueAt", "2026-03-20T08:00:00Z")), token)
                    .assertNoErrors().path("$.data.createTask.id");

            Response response = graphQl.execute(UPDATE, Map.of("id", id, "input", Map.of("remindAt", "2026-03-19T08:00:00Z")), token)
                    .assertNoErrors();

            assertThat(response.<String>path("$.data.updateTask.dueAt")).startsWith("2026-03-20T08:00");
        }
    }

    @Nested
    class CategoriesAndTags {

        @Test
        void createsAndListsCategories() throws Exception {
            graphQl.execute("""
                    mutation { createCategory(input: { name: "Travail", color: "#123456" }) { id name color } }""", token).assertNoErrors();

            Response response = graphQl.execute("{ categories { name color } }", token).assertNoErrors();

            assertThat(response.<List<String>>path("$.data.categories[*].name")).containsExactly("Travail");
        }

        @Test
        void duplicateCategoryNameIsAValidationError() throws Exception {
            String create = """
                    mutation { createCategory(input: { name: "Sport", color: "#123456" }) { id } }""";
            graphQl.execute(create, token).assertNoErrors();

            graphQl.execute(create, token).assertErrorCode("VALIDATION");
        }

        @Test
        void blankCategoryNameIsAValidationError() throws Exception {
            graphQl.execute("""
                    mutation { createCategory(input: { name: "", color: "#123456" }) { id } }""", token).assertErrorCode("VALIDATION");
        }

        @Test
        void createsAndListsTags() throws Exception {
            graphQl.execute("""
                    mutation { createTag(input: { name: "urgent", color: "#ff0000" }) { id } }""", token).assertNoErrors();

            Response response = graphQl.execute("{ tags { name } }", token).assertNoErrors();

            assertThat(response.<List<String>>path("$.data.tags[*].name")).containsExactly("urgent");
        }

        @Test
        void blankTagNameIsAValidationError() throws Exception {
            graphQl.execute("""
                    mutation { createTag(input: { name: " ", color: "#ff0000" }) { id } }""", token).assertErrorCode("VALIDATION");
        }

        @Test
        void categoriesOfOtherUsersAreNotListed() throws Exception {
            String other = AuthSupport.bearer(AuthSupport.registerAndLogin(mvc, "autre@test.dev"));
            graphQl.execute("""
                    mutation { createCategory(input: { name: "Secret", color: "#000000" }) { id } }""", other).assertNoErrors();

            assertThat(graphQl.execute("{ categories { name } }", token).assertNoErrors().<List<String>>path("$.data.categories[*].name"))
                    .isEmpty();
        }
    }
}
