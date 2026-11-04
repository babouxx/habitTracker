package com.baboux.perso.habittracker.batch;

import com.baboux.perso.habittracker.habit.DayOutcome;
import com.baboux.perso.habittracker.habit.Habit;
import com.baboux.perso.habittracker.habit.HabitEntry;
import com.baboux.perso.habittracker.habit.HabitEntryRepository;
import com.baboux.perso.habittracker.habit.HabitEntrySource;
import com.baboux.perso.habittracker.habit.HabitEntryStatus;
import com.baboux.perso.habittracker.habit.HabitRepository;
import com.baboux.perso.habittracker.habit.HabitService;
import com.baboux.perso.habittracker.habit.StreakService;
import com.baboux.perso.habittracker.scoring.ScoringService;
import com.baboux.perso.habittracker.user.AppUser;
import com.baboux.perso.habittracker.user.AppUserRepository;
import com.baboux.perso.habittracker.user.UserTime;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Le travail de chaque step du job nocturne (plan §6). Chaque méthode est idempotente : relancer le job après
 * un échec ne duplique rien et ne ré-applique aucun effet.
 */
@Component
class NightlyMaintenance {

    private final HabitRepository habitRepository;
    private final HabitEntryRepository entryRepository;
    private final HabitService habitService;
    private final StreakService streakService;
    private final ScoringService scoringService;
    private final AppUserRepository userRepository;
    private final UserTime userTime;

    NightlyMaintenance(HabitRepository habitRepository, HabitEntryRepository entryRepository, HabitService habitService,
                       StreakService streakService, ScoringService scoringService, AppUserRepository userRepository,
                       UserTime userTime) {
        this.habitRepository = habitRepository;
        this.entryRepository = entryRepository;
        this.habitService = habitService;
        this.streakService = streakService;
        this.scoringService = scoringService;
        this.userRepository = userRepository;
        this.userTime = userTime;
    }

    void closeHabitDays() {
        for (Habit habit : habitRepository.findAllActiveWithRule()) {
            LocalDate today = userTime.today(habit.getUserId());
            if (habit.isWeekly()) {
                habitService.refreshStreak(habit, today);   // aucune ligne à écrire : la semaine se déduit des saisies
            } else if (habit.tracksStreak() && habitService.isDueOn(habit, today.minusDays(1))) {
                closeDay(habit, today, today.minusDays(1));
            }
        }
    }

    /** L'insertion conditionnelle décide de tout : si la ligne existe déjà, le streak ne bouge pas une seconde fois. */
    private void closeDay(Habit habit, LocalDate today, LocalDate day) {
        Optional<HabitEntry> entry = entryRepository.findByHabitIdAndEntryDate(habit.getId(), day);
        if (entry.isPresent()) {
            // Saisie en dessous de l'objectif : tant que la journée était ouverte elle ne comptait pas, elle est close maintenant.
            if (entry.get().getStatus() == HabitEntryStatus.MISSED && entry.get().getSource() == HabitEntrySource.USER) {
                habitService.refreshStreak(habit, today);
            }
            return;
        }
        if (habit.passesWithoutEntry()) {
            if (insert(habit, day, HabitEntryStatus.DONE, HabitEntrySource.USER)) {
                habit.applyStreak(streakService.next(habit.streakState(), DayOutcome.DONE));
            }
            return;
        }
        boolean frozen = habit.getStreakFreezeStock() > 0;
        if (insert(habit, day, frozen ? HabitEntryStatus.FROZEN : HabitEntryStatus.MISSED,
                frozen ? HabitEntrySource.SYSTEM_FREEZE : HabitEntrySource.SYSTEM_MISSED)) {
            habit.applyStreak(streakService.next(habit.streakState(), DayOutcome.MISSED));
        }
    }

    private boolean insert(Habit habit, LocalDate day, HabitEntryStatus status, HabitEntrySource source) {
        return entryRepository.insertIfAbsent(habit.getId(), habit.getUserId(), day, status.name(), source.name()) == 1;
    }

    void closeDailyScores() {
        for (AppUser user : userRepository.findAll()) {
            scoringService.closeDay(user.getId(), userTime.today(user.getId()).minusDays(1));
        }
    }
}
