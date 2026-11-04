package com.baboux.perso.habittracker.scoring;

import com.baboux.perso.habittracker.task.Priority;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/** Pondération configurable (plan §7) ; un poids absent vaut 1. */
@ConfigurationProperties("scoring")
public record ScoringProperties(Map<Priority, Double> priorityWeights, Map<String, Double> categoryWeights) {

    public ScoringProperties {
        priorityWeights = priorityWeights == null ? Map.of() : Map.copyOf(priorityWeights);
        categoryWeights = categoryWeights == null ? Map.of() : Map.copyOf(categoryWeights);
        if (priorityWeights.values().stream().anyMatch(weight -> weight < 0)
                || categoryWeights.values().stream().anyMatch(weight -> weight < 0)) {
            throw new IllegalArgumentException("les poids de score doivent être positifs");
        }
    }
}
