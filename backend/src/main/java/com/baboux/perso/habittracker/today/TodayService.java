package com.baboux.perso.habittracker.today;

import com.baboux.perso.habittracker.habit.HabitService;
import com.baboux.perso.habittracker.habit.HabitService.HabitView;
import com.baboux.perso.habittracker.scoring.ScoringService;
import com.baboux.perso.habittracker.task.Task;
import com.baboux.perso.habittracker.task.TaskRepository;
import com.baboux.perso.habittracker.task.TaskService.TaskView;
import com.baboux.perso.habittracker.task.TaskStatus;
import com.baboux.perso.habittracker.user.UserTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Écran principal : tâches dues ou en retard, rappels arrivés à échéance, habitudes prévues. */
@Service
public class TodayService {

    private static final List<TaskStatus> OPEN = List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS);

    public record TodayView(LocalDate date, List<TaskView> tasks, List<TaskView> reminders, List<TaskView> upcomingReminders,
                            List<HabitView> habits, Double score) {
    }

    private final TaskRepository taskRepository;
    private final HabitService habitService;
    private final ScoringService scoringService;
    private final UserTime userTime;
    private final Clock clock;

    public TodayService(TaskRepository taskRepository, HabitService habitService, ScoringService scoringService,
                        UserTime userTime, Clock clock) {
        this.taskRepository = taskRepository;
        this.habitService = habitService;
        this.scoringService = scoringService;
        this.userTime = userTime;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TodayView forDate(Long userId, LocalDate requestedDate) {
        LocalDate today = userTime.today(userId);
        LocalDate date = requestedDate == null ? today : requestedDate;
        ZoneId zone = userTime.zone(userId);
        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant nextDayStart = date.plusDays(1).atStartOfDay(zone).toInstant();
        boolean isToday = date.equals(today);

        // Retard et rappels n'ont de sens que vus d'aujourd'hui : le détail d'un autre jour montre seulement ce jour-là.
        List<Task> tasks = isToday
                ? taskRepository.findDueOrOverdue(userId, dayStart, nextDayStart, TaskStatus.DONE, TaskStatus.CANCELLED)
                : taskRepository.findDueBetween(userId, dayStart, nextDayStart);
        List<Task> reminders = isToday ? taskRepository.findFiredReminders(userId, clock.instant(), nextDayStart, OPEN) : List.of();
        List<Task> upcoming = isToday ? taskRepository.findUpcomingReminders(userId, clock.instant(), OPEN) : List.of();

        return new TodayView(date, views(tasks), views(reminders), views(upcoming),
                habitService.dueOn(userId, date), scoringService.dailyScore(userId, date).globalScore());
    }

    private static List<TaskView> views(List<Task> tasks) {
        return tasks.stream().map(TaskView::of).toList();
    }
}
