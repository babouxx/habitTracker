package com.baboux.perso.habittracker.batch;

import com.baboux.perso.habittracker.habit.Habit;
import com.baboux.perso.habittracker.habit.HabitEntryRepository;
import com.baboux.perso.habittracker.habit.HabitEntrySource;
import com.baboux.perso.habittracker.habit.HabitEntryStatus;
import com.baboux.perso.habittracker.habit.HabitRepository;
import com.baboux.perso.habittracker.habit.HabitService;
import com.baboux.perso.habittracker.scoring.ScoringService;
import com.baboux.perso.habittracker.user.AppUser;
import com.baboux.perso.habittracker.user.AppUserRepository;
import com.baboux.perso.habittracker.user.UserTime;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Le travail de chaque step du job nocturne (plan §6). Chaque méthode est idempotente : relancer le job après
 * un échec ne duplique rien et ne ré-applique aucun effet.
 */
@Component
class NightlyMaintenance {

    private final HabitRepository habitRepository;
    private final HabitEntryRepository entryRepository;
    private final HabitService habitService;
    private final ScoringService scoringService;
    private final AppUserRepository userRepository;
    private final UserTime userTime;

    NightlyMaintenance(HabitRepository habitRepository, HabitEntryRepository entryRepository, HabitService habitService,
                       ScoringService scoringService, AppUserRepository userRepository,
                       UserTime userTime) {
        this.habitRepository = habitRepository;
        this.entryRepository = entryRepository;
        this.habitService = habitService;
        this.scoringService = scoringService;
        this.userRepository = userRepository;
        this.userTime = userTime;
    }

    void closeHabitDays() {
        for (Habit habit : habitRepository.findAllActiveWithRule()) {
            LocalDate today = userTime.today(habit.getUserId());
            if (!habit.isWeekly() && habitService.isDueOn(habit, today.minusDays(1))) {
                closeDay(habit, today.minusDays(1));
            }
            habitService.refreshStreak(habit, today);   // rejeu complet : reprend aussi l'existant au premier passage
        }
    }

    /** Écrit la ligne de la veille si elle manque ; le streak, lui, est toujours recalculé depuis l'historique. */
    private void closeDay(Habit habit, LocalDate day) {
        if (entryRepository.findByHabitIdAndEntryDate(habit.getId(), day).isPresent()) {
            return;
        }
        if (habit.passesWithoutEntry()) {
            insert(habit, day, HabitEntryStatus.DONE, HabitEntrySource.USER);
            return;
        }
        boolean frozen = habit.getStreakFreezeStock() > 0;
        insert(habit, day, frozen ? HabitEntryStatus.FROZEN : HabitEntryStatus.MISSED,
                frozen ? HabitEntrySource.SYSTEM_FREEZE : HabitEntrySource.SYSTEM_MISSED);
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
