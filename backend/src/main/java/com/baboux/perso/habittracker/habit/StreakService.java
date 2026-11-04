package com.baboux.perso.habittracker.habit;

import java.util.List;

/**
 * Machine à états streak / gel (plan §7), fonction pure sans dépendance Spring.
 *
 * <p>Le gain de gel suit un compteur dédié et non le streak courant : sinon un gel consommé
 * "réapparaîtrait" au jour suivant, le streak étant encore supérieur à 6.
 */
public class StreakService {

    private static final int DAYS_PER_FREEZE = 6;
    private static final int MAX_FREEZES = 2;

    public StreakState next(StreakState state, DayOutcome outcome) {
        return switch (outcome) {
            case DONE -> afterDone(state);
            case MISSED -> afterMissed(state);
        };
    }

    public StreakState recomputeFromHistory(List<DayOutcome> days) {
        StreakState state = StreakState.initial();
        for (DayOutcome day : days) {
            state = next(state, day);
        }
        return state;
    }

    private StreakState afterDone(StreakState state) {
        int streak = state.currentStreak() + 1;
        int best = Math.max(state.bestStreak(), streak);
        int counter = state.daysSinceLastFreeze() + 1;
        if (counter < DAYS_PER_FREEZE) {
            return new StreakState(streak, best, state.freezeStock(), counter);
        }
        return new StreakState(streak, best, Math.min(state.freezeStock() + 1, MAX_FREEZES), 0);
    }

    private StreakState afterMissed(StreakState state) {
        if (state.freezeStock() > 0) {
            return new StreakState(state.currentStreak(), state.bestStreak(), state.freezeStock() - 1, state.daysSinceLastFreeze());
        }
        return new StreakState(0, state.bestStreak(), 0, 0);
    }
}
