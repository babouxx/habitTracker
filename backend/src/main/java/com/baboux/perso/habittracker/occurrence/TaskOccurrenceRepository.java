package com.baboux.perso.habittracker.occurrence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TaskOccurrenceRepository extends JpaRepository<TaskOccurrence, Long> {

    /** Bornes incluses ; s'appuie sur l'index (user_id, occurrence_date). */
    List<TaskOccurrence> findByUserIdAndOccurrenceDateBetween(Long userId, LocalDate from, LocalDate to);
}
