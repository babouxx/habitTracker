package com.baboux.perso.habittracker.occurrence;

import java.time.LocalDate;

/**
 * Occurrence telle que vue par le client, qu'elle soit en base ({@code materialized = true})
 * ou calculée à la volée ({@code materialized = false}, {@code id == null}, toujours PENDING).
 */
public record OccurrenceView(Long id, Long taskId, LocalDate date, OccurrenceStatus status, boolean materialized) {

    static OccurrenceView of(TaskOccurrence occurrence) {
        return new OccurrenceView(occurrence.getId(), occurrence.getTask().getId(), occurrence.getOccurrenceDate(),
                occurrence.getStatus(), true);
    }

    static OccurrenceView virtual(Long taskId, LocalDate date) {
        return new OccurrenceView(null, taskId, date, OccurrenceStatus.PENDING, false);
    }
}
