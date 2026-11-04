package com.baboux.perso.habittracker.habit;

public record StreakState(int currentStreak, int bestStreak, int freezeStock, int daysSinceLastFreeze) {

    public static StreakState initial() {
        return new StreakState(0, 0, 0, 0);
    }
}
