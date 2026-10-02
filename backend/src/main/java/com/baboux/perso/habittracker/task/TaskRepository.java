package com.baboux.perso.habittracker.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {

    /** Tâches récurrentes non archivées, règle chargée d'avance (évite un N+1 dans OccurrenceService). */
    @Query("""
            select t from Task t join fetch t.recurrenceRule
            where t.userId = :userId and t.archivedAt is null""")
    List<Task> findActiveRecurringByUserId(Long userId);
}
