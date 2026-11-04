package com.baboux.perso.habittracker.task;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    Optional<Task> findByIdAndUserIdAndArchivedAtIsNull(Long id, Long userId);

    /** Pagination par clé : stable même si des tâches sont créées entre deux pages. */
    @Query("""
            select t from Task t
            where t.userId = :userId and t.archivedAt is null and t.id > :afterId
            order by t.id""")
    List<Task> findPage(Long userId, long afterId, Limit limit);

    /** Vue "Aujourd'hui" : tout ce qui est dû ce jour-là, plus le retard encore ouvert (une tâche ne disparaît pas). */
    @Query("""
            select t from Task t
            where t.userId = :userId and t.archivedAt is null
              and t.status <> :cancelled
              and t.dueAt < :nextDayStart
              and (t.dueAt >= :dayStart or t.status <> :done)
            order by t.dueAt""")
    List<Task> findDueOrOverdue(Long userId, Instant dayStart, Instant nextDayStart, TaskStatus done, TaskStatus cancelled);

    @Query("""
            select t from Task t
            where t.userId = :userId and t.archivedAt is null
              and t.dueAt >= :dayStart and t.dueAt < :nextDayStart
            order by t.dueAt""")
    List<Task> findDueBetween(Long userId, Instant dayStart, Instant nextDayStart);

    /** Rappels arrivés à échéance : ils restent affichés tant que la tâche est ouverte et que l'échéance n'est pas déjà listée. */
    @Query("""
            select t from Task t
            where t.userId = :userId and t.archivedAt is null
              and t.status in :open and t.remindAt <= :now
              and (t.dueAt is null or t.dueAt >= :nextDayStart)
            order by t.remindAt""")
    List<Task> findFiredReminders(Long userId, Instant now, Instant nextDayStart, Collection<TaskStatus> open);

    /** Ce que le téléphone doit planifier en notification locale. */
    @Query("""
            select t from Task t
            where t.userId = :userId and t.archivedAt is null
              and t.status in :open and t.remindAt > :now
            order by t.remindAt""")
    List<Task> findUpcomingReminders(Long userId, Instant now, Collection<TaskStatus> open);

    /** Couples [id de tâche, Tag]. */
    @Query("select t.id, tag from Task t join t.tags tag where t.id in :taskIds order by tag.name")
    List<Object[]> findTagsByTaskIds(Collection<Long> taskIds);
}
