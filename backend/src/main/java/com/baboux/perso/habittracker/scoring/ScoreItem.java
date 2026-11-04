package com.baboux.perso.habittracker.scoring;

import com.baboux.perso.habittracker.task.Priority;

/** Un élément prévu un jour donné ; {@code category} est nullable. */
public record ScoreItem(double completion, Priority priority, String category) {

    public ScoreItem {
        if (!(completion >= 0 && completion <= 1)) {
            throw new IllegalArgumentException("completion doit être entre 0 et 1 : " + completion);
        }
    }
}
