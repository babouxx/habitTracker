package com.baboux.perso.habittracker.occurrence;

import com.baboux.perso.habittracker.recurrence.RecurrenceEngine;
import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.List;

import static java.time.DayOfWeek.MONDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Tâche 1.3 — lecture hybride des occurrences (plan §6), sans le job Batch.
 *
 * <p>Contrat attendu (package {@code com.baboux.perso.habittracker.occurrence}) :
 * <pre>
 * enum OccurrenceStatus { PENDING, DONE, MISSED, SKIPPED }
 * record OccurrenceView(Long id, Long taskId, LocalDate date, OccurrenceStatus status, boolean materialized)
 *        // id == null pour une occurrence virtuelle
 * OccurrenceService
 *   List&lt;OccurrenceView&gt; findOccurrences(long userId, LocalDate from, LocalDate to)  // bornes incluses
 * </pre>
 *
 * <p>Règle : pour chaque tâche récurrente de l'utilisateur et chaque date de [from, to] où la règle tombe,
 * on renvoie la ligne {@code task_occurrence} si elle existe (materialized = true), sinon une occurrence
 * virtuelle PENDING calculée à la volée (materialized = false). <b>La lecture n'écrit jamais en base</b> (principe §2.1).
 *
 * <p>Si ton {@code OccurrenceService} a besoin d'autres beans que les repositories et le moteur,
 * ajoute-les dans le {@code @Import} ci-dessous.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({OccurrenceService.class, RecurrenceEngine.class})
class OccurrenceServiceIT extends AbstractPostgresIT {

    private static final LocalDate JAN_1 = LocalDate.of(2026, 1, 1);

    @Autowired
    OccurrenceService occurrenceService;

    @Autowired
    DataSource dataSource;

    TestDatabase db;
    long userId;

    @BeforeEach
    void setUp() {
        db = new TestDatabase(new JdbcTemplate(dataSource));
        userId = db.insertUser("occurrences@test.dev");
    }

    @Test
    void materializedOccurrenceIsReturnedWithItsStoredStatus() {
        long rule = db.insertDailyRule(userId, JAN_1);
        long task = db.insertTask(userId, "Sport", rule);
        db.insertOccurrence(task, userId, rule, JAN_1, "DONE");

        List<OccurrenceView> result = occurrenceService.findOccurrences(userId, JAN_1, JAN_1);

        assertThat(result)
                .extracting(OccurrenceView::taskId, OccurrenceView::date, OccurrenceView::status, OccurrenceView::materialized)
                .containsExactly(tuple(task, JAN_1, OccurrenceStatus.DONE, true));
    }

    @Test
    void dateWithoutRowIsComputedAsVirtualPendingOccurrence() {
        long rule = db.insertDailyRule(userId, JAN_1);
        long task = db.insertTask(userId, "Lecture", rule);
        LocalDate farAway = JAN_1.plusDays(60);

        List<OccurrenceView> result = occurrenceService.findOccurrences(userId, farAway, farAway);

        assertThat(result)
                .extracting(OccurrenceView::taskId, OccurrenceView::date, OccurrenceView::status, OccurrenceView::materialized)
                .containsExactly(tuple(task, farAway, OccurrenceStatus.PENDING, false));
        assertThat(result.getFirst().id()).as("une occurrence virtuelle n'a pas d'id en base").isNull();
    }

    @Test
    void mixesMaterializedAndVirtualWithoutDuplicates() {
        long rule = db.insertDailyRule(userId, JAN_1);
        long task = db.insertTask(userId, "Méditation", rule);
        db.insertOccurrence(task, userId, rule, JAN_1, "DONE");
        db.insertOccurrence(task, userId, rule, JAN_1.plusDays(1), "MISSED");

        List<OccurrenceView> result = occurrenceService.findOccurrences(userId, JAN_1, JAN_1.plusDays(3));

        assertThat(result)
                .extracting(OccurrenceView::date, OccurrenceView::status, OccurrenceView::materialized)
                .containsExactlyInAnyOrder(
                        tuple(JAN_1, OccurrenceStatus.DONE, true),
                        tuple(JAN_1.plusDays(1), OccurrenceStatus.MISSED, true),
                        tuple(JAN_1.plusDays(2), OccurrenceStatus.PENDING, false),
                        tuple(JAN_1.plusDays(3), OccurrenceStatus.PENDING, false));
    }

    @Test
    void onlyDatesMatchingTheRuleAreReturned() {
        long rule = db.insertWeeklyRule(userId, JAN_1, MONDAY);
        db.insertTask(userId, "Courses", rule);

        List<OccurrenceView> result = occurrenceService.findOccurrences(userId, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 14));

        assertThat(result).extracting(OccurrenceView::date)
                .containsExactlyInAnyOrder(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 12));
    }

    /** L'historique matérialisé fait foi, même si la règle actuelle ne tombe plus ce jour-là. */
    @Test
    void materializedRowIsKeptEvenIfTheRuleNoLongerMatchesThatDate() {
        long rule = db.insertWeeklyRule(userId, JAN_1, MONDAY);
        long task = db.insertTask(userId, "Courses", rule);
        LocalDate tuesday = LocalDate.of(2026, 1, 6);
        db.insertOccurrence(task, userId, rule, tuesday, "DONE");

        List<OccurrenceView> result = occurrenceService.findOccurrences(userId, tuesday, tuesday);

        assertThat(result).extracting(OccurrenceView::date, OccurrenceView::materialized)
                .containsExactly(tuple(tuesday, true));
    }

    @Test
    void readingNeverWritesToTheDatabase() {
        long rule = db.insertDailyRule(userId, JAN_1);
        long task = db.insertTask(userId, "Eau", rule);
        db.insertOccurrence(task, userId, rule, JAN_1, "DONE");
        int before = db.count("SELECT count(*) FROM task_occurrence");

        List<OccurrenceView> result = occurrenceService.findOccurrences(userId, JAN_1, JAN_1.plusDays(90));

        assertThat(result).hasSize(91);
        assertThat(db.count("SELECT count(*) FROM task_occurrence")).as("aucune ligne créée par une lecture").isEqualTo(before);
    }

    @Test
    void oneShotTasksHaveNoOccurrences() {
        db.insertTask(userId, "Appeler le plombier", null);

        assertThat(occurrenceService.findOccurrences(userId, JAN_1, JAN_1.plusDays(10))).isEmpty();
    }

    @Test
    void noVirtualOccurrenceAfterTheRuleEndDate() {
        long rule = db.insertDailyRuleEndingOn(userId, JAN_1, JAN_1.plusDays(2));
        db.insertTask(userId, "Cure", rule);

        assertThat(occurrenceService.findOccurrences(userId, JAN_1, JAN_1.plusDays(10))).hasSize(3);
    }

    @Test
    void otherUsersOccurrencesAreNeverReturned() {
        long otherUser = db.insertUser("intrus@test.dev");
        long otherRule = db.insertDailyRule(otherUser, JAN_1);
        long otherTask = db.insertTask(otherUser, "Pas à moi", otherRule);
        db.insertOccurrence(otherTask, otherUser, otherRule, JAN_1, "DONE");

        assertThat(occurrenceService.findOccurrences(userId, JAN_1, JAN_1.plusDays(5))).isEmpty();
    }
}
