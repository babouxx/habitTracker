package com.baboux.perso.habittracker.habit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HabitEntryRepository extends JpaRepository<HabitEntry, Long> {

    Optional<HabitEntry> findByHabitIdAndEntryDate(Long habitId, LocalDate entryDate);

    List<HabitEntry> findByHabitIdOrderByEntryDate(Long habitId);

    List<HabitEntry> findByHabitIdAndEntryDateBetweenOrderByEntryDate(Long habitId, LocalDate from, LocalDate to);

    List<HabitEntry> findByUserIdAndEntryDate(Long userId, LocalDate entryDate);

    long countByHabitIdAndStatusAndEntryDateBetween(Long habitId, HabitEntryStatus status, LocalDate from, LocalDate to);

    /** Renvoie 1 si la ligne a été créée, 0 si le jour était déjà renseigné. */
    @Modifying
    @Query(value = """
            INSERT INTO habit_entry (habit_id, user_id, entry_date, status, source)
            VALUES (:habitId, :userId, :date, CAST(:status AS habit_entry_status), CAST(:source AS habit_entry_source))
            ON CONFLICT (habit_id, entry_date) DO NOTHING""", nativeQuery = true)
    int insertIfAbsent(Long habitId, Long userId, LocalDate date, String status, String source);
}
