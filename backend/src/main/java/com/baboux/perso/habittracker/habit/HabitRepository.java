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
    @Query("select h from Habit h join fetch h.recurrenceRule where h.active = true")
    List<Habit> findAllActiveWithRule();
}
