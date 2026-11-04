package com.baboux.perso.habittracker.scoring;

import com.baboux.perso.habittracker.habit.Habit;
import com.baboux.perso.habittracker.habit.HabitEntry;
import com.baboux.perso.habittracker.habit.HabitEntryRepository;
import com.baboux.perso.habittracker.habit.HabitEntryStatus;
import com.baboux.perso.habittracker.habit.HabitRepository;
import com.baboux.perso.habittracker.habit.HabitService;
import com.baboux.perso.habittracker.task.Priority;
import com.baboux.perso.habittracker.user.UserTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les jours clos sont lus dans {@code daily_score}, écrit par le batch ; le jour courant est calculé à la volée.
 * SKIPPED, CANCELLED et FROZEN sont neutres : ne pas faire ce qu'on a explicitement écarté ne pénalise pas.
 */
@Service
public class ScoringService {

    public record DailyScore(LocalDate date, Double globalScore) {
    }

    private final JdbcTemplate jdbc;
    private final ScoreCalculator calculator;
    private final HabitRepository habitRepository;
    private final HabitEntryRepository entryRepository;
    private final HabitService habitService;
    private final UserTime userTime;

    public ScoringService(JdbcTemplate jdbc, ScoreCalculator calculator, HabitRepository habitRepository,
                          HabitEntryRepository entryRepository, HabitService habitService, UserTime userTime) {
        this.jdbc = jdbc;
        this.calculator = calculator;
        this.habitRepository = habitRepository;
        this.entryRepository = entryRepository;
        this.habitService = habitService;
        this.userTime = userTime;
    }

    @Transactional(readOnly = true)
    public DailyScore dailyScore(Long userId, LocalDate date) {
        LocalDate today = userTime.today(userId);
        if (date.equals(today)) {
            return new DailyScore(date, calculator.globalScore(itemsOf(userId, today)));
        }
        return readClosed(userId, date).orElse(new DailyScore(date, null));
    }

    @Transactional(readOnly = true)
    public List<DailyScore> heatmap(Long userId, int year) {
        List<DailyScore> days = new ArrayList<>(jdbc.query("""
                        SELECT score_date, global_score FROM daily_score
                        WHERE user_id = ? AND score_date BETWEEN ? AND ?
                        ORDER BY score_date""",
                (row, index) -> new DailyScore(row.getDate(1).toLocalDate(), toDouble(row.getBigDecimal(2))),
                userId, Date.valueOf(LocalDate.of(year, 1, 1)), Date.valueOf(LocalDate.of(year, 12, 31))));
        LocalDate today = userTime.today(userId);
        if (today.getYear() == year) {
            days.removeIf(day -> day.date().equals(today));
            Double score = calculator.globalScore(itemsOf(userId, today));
            if (score != null) {
                days.add(new DailyScore(today, score));
            }
        }
        return days;
    }

    /** Clôture d'un jour passé : upsert, pour que relancer le batch ne duplique rien. */
    @Transactional
    public void closeDay(Long userId, LocalDate date) {
        Double score = calculator.globalScore(itemsOf(userId, date));
        jdbc.update("""
                        INSERT INTO daily_score (user_id, score_date, global_score) VALUES (?, ?, ?)
                        ON CONFLICT (user_id, score_date)
                        DO UPDATE SET global_score = EXCLUDED.global_score, computed_at = now()""",
                userId, Date.valueOf(date),
                score == null ? null : BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP));
    }

    private Optional<DailyScore> readClosed(Long userId, LocalDate date) {
        return jdbc.query("SELECT global_score FROM daily_score WHERE user_id = ? AND score_date = ?",
                        (row, index) -> new DailyScore(date, toDouble(row.getBigDecimal(1))),
                        userId, Date.valueOf(date))
                .stream().findFirst();
    }

    private List<ScoreItem> itemsOf(Long userId, LocalDate date) {
        List<ScoreItem> items = new ArrayList<>(taskItems(userId, date));
        items.addAll(habitItems(userId, date));
        return items;
    }

    /** Une tâche compte le jour de son échéance, au prorata de ses sous-tâches si elle en a. */
    private List<ScoreItem> taskItems(Long userId, LocalDate date) {
        ZoneId zone = userTime.zone(userId);
        OffsetDateTime dayStart = date.atStartOfDay(zone).toOffsetDateTime();
        OffsetDateTime nextDayStart = date.plusDays(1).atStartOfDay(zone).toOffsetDateTime();
        return jdbc.query("""
                        SELECT t.status::text, t.priority::text, c.name,
                               count(s.id) AS total, count(s.id) FILTER (WHERE s.done) AS done
                        FROM task t
                        LEFT JOIN category c ON c.id = t.category_id
                        LEFT JOIN subtask s ON s.task_id = t.id
                        WHERE t.user_id = ? AND t.archived_at IS NULL
                          AND t.status <> 'CANCELLED' AND t.due_at >= ? AND t.due_at < ?
                        GROUP BY t.id, c.name""",
                (row, index) -> {
                    long total = row.getLong("total");
                    double completion = "DONE".equals(row.getString(1)) ? 1
                            : total == 0 ? 0 : (double) row.getLong("done") / total;
                    return new ScoreItem(completion, Priority.valueOf(row.getString(2)), row.getString(3));
                },
                userId, dayStart, nextDayStart);
    }

    private List<ScoreItem> habitItems(Long userId, LocalDate date) {
        Map<Long, HabitEntry> entryByHabit = entryRepository.findByUserIdAndEntryDate(userId, date).stream()
                .collect(Collectors.toMap(entry -> entry.getHabit().getId(), Function.identity()));

        List<ScoreItem> items = new ArrayList<>();
        for (Habit habit : habitRepository.findAllForUser(userId)) {
            HabitEntry entry = entryByHabit.get(habit.getId());
            HabitEntryStatus status = entry == null ? null : entry.getStatus();
            boolean neutral = status == HabitEntryStatus.SKIPPED || status == HabitEntryStatus.FROZEN
                    || (habit.isWeekly() && status != HabitEntryStatus.DONE);   // un jour libre ne pénalise pas N fois par semaine
            if (habitService.isDueOn(habit, date) && !neutral) {
                String category = habit.getCategory() == null ? null : habit.getCategory().getName();
                items.add(new ScoreItem(habit.completion(entry), Priority.MEDIUM, category));
            }
        }
        return items;
    }

    private static Double toDouble(BigDecimal score) {
        return score == null ? null : score.doubleValue();
    }
}
