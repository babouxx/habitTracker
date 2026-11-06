package com.baboux.perso.habittracker.habit;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface HabitRepository extends JpaRepository<Habit, Long> {

    Optional<Habit> findByIdAndUserId(Long id, Long userId);

    @Query("""
            select h from Habit h left join fetch h.recurrenceRule left join fetch h.category
            where h.userId = :userId order by h.id""")
    List<Habit> findAllForUser(Long userId);

    /** Verrou de ligne : deux coches simultanées ne doivent pas écraser le streak l'une de l'autre (plan §7). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Habit h where h.id = :id and h.userId = :userId")
    Optional<Habit> findForUpdate(Long id, Long userId);

    /** Tous utilisateurs confondus, pour la détection nocturne des jours manqués. */
    @Query("""
            select h from Habit h join fetch h.recurrenceRule
            where not exists (select 1 from HabitArchivePeriod p where p.habitId = h.id and p.restoredOn is null)""")
    List<Habit> findAllActiveWithRule();

    /** La plus récemment archivée d'abord. */
    @Query("""
            select h from Habit h left join fetch h.recurrenceRule left join fetch h.category
            join HabitArchivePeriod p on p.habitId = h.id
            where h.userId = :userId and p.restoredOn is null
            order by p.archivedOn desc, p.id desc""")
    List<Habit> findArchivedForUser(Long userId);
}
