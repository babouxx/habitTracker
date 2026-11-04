package com.baboux.perso.habittracker.scoring;

import org.springframework.stereotype.Component;

import java.util.List;

/** global = Σ(score × poids) / Σ(poids) × 100 ; sans poids, le jour est neutre : {@code null}, jamais 0. */
@Component
public class ScoreCalculator {

    private final ScoringProperties properties;

    public ScoreCalculator(ScoringProperties properties) {
        this.properties = properties;
    }

    public Double globalScore(List<ScoreItem> items) {
        double weighted = 0;
        double totalWeight = 0;
        for (ScoreItem item : items) {
            double weight = weightOf(item);
            weighted += item.completion() * weight;
            totalWeight += weight;
        }
        return totalWeight == 0 ? null : weighted / totalWeight * 100;
    }

    private double weightOf(ScoreItem item) {
        double categoryWeight = item.category() == null ? 1.0 : properties.categoryWeights().getOrDefault(item.category(), 1.0);
        return properties.priorityWeights().getOrDefault(item.priority(), 1.0) * categoryWeight;
    }
}
