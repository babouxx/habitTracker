package com.baboux.perso.habittracker.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubtaskRepository extends JpaRepository<Subtask, Long> {

    @Query("select s from Subtask s where s.task.id in :taskIds order by s.position")
    List<Subtask> findByTaskIds(Collection<Long> taskIds);

    @Query("""
            select s from Subtask s join fetch s.task t
            where s.id = :id and t.userId = :userId and t.archivedAt is null""")
    Optional<Subtask> findOwned(Long id, Long userId);

    long countByTaskId(Long taskId);
}
