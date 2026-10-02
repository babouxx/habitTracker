package com.baboux.perso.habittracker.occurrence;

/** Pas de POSTPONED : une occurrence récurrente ne se reporte jamais (plan §12.3). */
public enum OccurrenceStatus {
    PENDING,
    DONE,
    MISSED,
    SKIPPED
}
