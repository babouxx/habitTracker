package com.baboux.perso.habittracker.habit;

import com.baboux.perso.habittracker.category.Category;
import com.baboux.perso.habittracker.category.CategoryRepository;
import com.baboux.perso.habittracker.common.InvalidInputException;
import com.baboux.perso.habittracker.common.NotFoundException;
import com.baboux.perso.habittracker.recurrence.RecurrenceEngine;
import com.baboux.perso.habittracker.recurrence.RecurrenceRule;
import com.baboux.perso.habittracker.task.GlobalId;
import com.baboux.perso.habittracker.user.UserTime;
import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class HabitService {

    private static final String DURATION_UNIT = "min";

    public record HabitView(Long id, String name, HabitTrackingType trackingType, HabitGoalType goalType, boolean archived,
                            Long categoryId, Long recurrenceRuleId, Integer timesPerWeek, int currentStreak, int bestStreak,
                            int streakFreezeStock, Double targetValue, String unit) {

        static HabitView of(Habit habit) {
            return new HabitView(habit.getId(), habit.getName(), habit.getTrackingType(), habit.getGoalType(), habit.isArchived(),
                    habit.getCategory() == null ? null : habit.getCategory().getId(),
                    habit.getRecurrenceRule() == null ? null : habit.getRecurrenceRule().getId(),
                    habit.getTimesPerWeek() == null ? null : habit.getTimesPerWeek().intValue(),
                    habit.getCurrentStreak(), habit.getBestStreak(), habit.getStreakFreezeStock(),
                    habit.getTargetValue() == null ? null : habit.getTargetValue().doubleValue(), habit.getUnit());
        }
    }

    public record HabitEntryView(Long id, LocalDate date, HabitEntryStatus status, Double value, String note) {

        static HabitEntryView of(HabitEntry entry) {
            return new HabitEntryView(entry.getId(), entry.getEntryDate(), entry.getStatus(),
                    entry.getValue() == null ? null : entry.getValue().doubleValue(), entry.getNote());
        }
    }

    public record RecurrenceView(StoredRecurrenceType type, LocalDate startDate, LocalDate endDate, Integer intervalDays,
                                 List<Integer> daysOfWeek, Short monthDay, Short monthWeekOrdinal, Short monthWeekDay) {

        static RecurrenceView of(RecurrenceRuleEntity rule) {
            List<Integer> days = rule.getDaysOfWeek() == null ? null
                    : Arrays.stream(rule.getDaysOfWeek()).map(Short::intValue).toList();
            return new RecurrenceView(rule.getType(), rule.getStartDate(), rule.getEndDate(), rule.getIntervalDays(), days,
                    rule.getMonthDay(), rule.getMonthWeekOrdinal(), rule.getMonthWeekDay());
        }
    }

    public record RecurrenceInput(StoredRecurrenceType type, LocalDate startDate, LocalDate endDate, Integer intervalDays,
                                  List<Integer> daysOfWeek, Integer monthDay, Integer monthWeekOrdinal, Integer monthWeekDay) {

        /** Les invariants vivent dans {@link RecurrenceRule} : on traduit juste son refus en erreur client. */
        RecurrenceRule toDomain() {
            try {
                RecurrenceRule rule = switch (type) {
                    case DAILY -> RecurrenceRule.daily(startDate);
                    case WEEKLY -> RecurrenceRule.weekly(startDate, days());
                    case MONTHLY -> monthly();
                    case CUSTOM -> {
                        if (intervalDays == null) {
                            throw new IllegalArgumentException("intervalDays obligatoire");
                        }
                        yield RecurrenceRule.everyNDays(startDate, intervalDays);
                    }
                };
                return endDate == null ? rule : rule.withEndDate(endDate);
            } catch (IllegalArgumentException | DateTimeException e) {
                throw new InvalidInputException("Récurrence invalide : " + e.getMessage());
            }
        }

        private Set<DayOfWeek> days() {
            return daysOfWeek == null ? Set.of() : daysOfWeek.stream().map(DayOfWeek::of).collect(Collectors.toSet());
        }

        private RecurrenceRule monthly() {
            if (monthDay != null) {
                return RecurrenceRule.monthlyOnDay(startDate, monthDay);
            }
            if (monthWeekOrdinal == null || monthWeekDay == null) {
                throw new IllegalArgumentException("monthDay, ou monthWeekOrdinal et monthWeekDay, obligatoires");
            }
            return RecurrenceRule.monthlyOnWeekday(startDate, monthWeekOrdinal, DayOfWeek.of(monthWeekDay));
        }
    }

    public record CreateHabitInput(@NotBlank @Size(max = 200) String name,
                                   HabitTrackingType trackingType,
                                   HabitGoalType goalType,
                                   String categoryId,
                                   @Valid RecurrenceInput recurrence,
                                   @Min(1) @Max(7) Integer timesPerWeek,
                                   Double targetValue,
                                   @Size(max = 50) String unit) {
    }

    /** {@code null} = champ inchangé, d'où le motif plutôt que {@code @NotBlank}. */
    public record UpdateHabitInput(@Pattern(regexp = "(?s).*\\S.*", message = "ne doit pas être vide") @Size(max = 200) String name,
                                   String categoryId,
                                   HabitGoalType goalType,
                                   Double targetValue,
                                   @Size(max = 50) String unit,
                                   @Valid RecurrenceInput recurrence,
                                   @Min(1) @Max(7) Integer timesPerWeek) {
    }

    private final HabitRepository habitRepository;
    private final HabitEntryRepository entryRepository;
    private final HabitArchivePeriodRepository archivePeriodRepository;
    private final EntityManager entityManager;
    private final CategoryRepository categoryRepository;
    private final RecurrenceRuleRepository recurrenceRuleRepository;
    private final RecurrenceEngine recurrenceEngine;
    private final StreakService streakService;
    private final UserTime userTime;

    public HabitService(HabitRepository habitRepository, HabitEntryRepository entryRepository,
                        HabitArchivePeriodRepository archivePeriodRepository, EntityManager entityManager,
                        CategoryRepository categoryRepository, RecurrenceRuleRepository recurrenceRuleRepository,
                        RecurrenceEngine recurrenceEngine, StreakService streakService, UserTime userTime) {
        this.habitRepository = habitRepository;
        this.entryRepository = entryRepository;
        this.archivePeriodRepository = archivePeriodRepository;
        this.entityManager = entityManager;
        this.categoryRepository = categoryRepository;
        this.recurrenceRuleRepository = recurrenceRuleRepository;
        this.recurrenceEngine = recurrenceEngine;
        this.streakService = streakService;
        this.userTime = userTime;
    }

    @Transactional(readOnly = true)
    public List<HabitView> list(Long userId, boolean archived) {
        return habitRepository.findAllForUser(userId).stream()
                .filter(habit -> habit.isArchived() == archived)
                .map(HabitView::of)
                .toList();
    }

    /** Insensible à la casse et aux espaces en trop ; la plus récemment archivée gagne. */
    @Transactional(readOnly = true)
    public HabitView archivedByName(Long userId, String name) {
        String wanted = normalized(name);
        return habitRepository.findArchivedForUser(userId).stream()
                .filter(habit -> normalized(habit.getName()).equals(wanted))
                .findFirst()
                .map(HabitView::of)
                .orElse(null);
    }

    private static String normalized(String name) {
        return name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    @Transactional
    public HabitView archive(Long userId, Long habitId) {
        Habit habit = habitRepository.findForUpdate(habitId, userId).orElseThrow(NotFoundException::new);
        if (!habit.isArchived()) {
            archivePeriodRepository.saveAndFlush(new HabitArchivePeriod(habitId, userTime.today(userId)));
            entityManager.refresh(habit);
        }
        return HabitView.of(habit);
    }

    /** Streak, gels et historique reviennent tels quels : les jours archivés étaient neutres. */
    @Transactional
    public HabitView restore(Long userId, Long habitId) {
        Habit habit = habitRepository.findForUpdate(habitId, userId).orElseThrow(NotFoundException::new);
        LocalDate today = userTime.today(userId);
        archivePeriodRepository.findByHabitIdAndRestoredOnIsNull(habitId).ifPresent(period -> {
            period.restoreOn(today);
            archivePeriodRepository.flush();
            entityManager.refresh(habit);
            refreshStreak(habit, today);
        });
        return HabitView.of(habit);
    }

    @Transactional(readOnly = true)
    public HabitView get(Long userId, Long habitId) {
        return HabitView.of(owned(userId, habitId));
    }

    /**
     * Habitudes à afficher ce jour-là. Un objectif hebdomadaire atteint disparaît pour le reste de la semaine,
     * sauf le jour où il a été saisi, pour pouvoir corriger.
     */
    @Transactional(readOnly = true)
    public List<HabitView> dueOn(Long userId, LocalDate date) {
        return habitRepository.findAllForUser(userId).stream()
                .filter(habit -> isDueOn(habit, date))
                .filter(habit -> !habit.isWeekly()
                        || doneInWeekOf(habit.getId(), date) < habit.getTimesPerWeek()
                        || entryRepository.findByHabitIdAndEntryDate(habit.getId(), date).isPresent())
                .map(HabitView::of)
                .toList();
    }

    public boolean isDueOn(Habit habit, LocalDate date) {
        return !habit.isArchived() && occursByRule(habit, date);
    }

    /** La règle seule, sans l'archivage : le rejeu d'un streak juge le passé, archivé ou non. */
    public boolean occursByRule(Habit habit, LocalDate date) {
        return habit.getRecurrenceRule() != null
                && recurrenceEngine.occursOn(habit.getRecurrenceRule().toDomain(), date);
    }

    @Transactional(readOnly = true)
    public int doneThisWeek(Long userId, Long habitId) {
        return doneInWeekOf(habitId, userTime.today(userId));
    }

    private int doneInWeekOf(Long habitId, LocalDate date) {
        LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return (int) entryRepository.countByHabitIdAndStatusAndEntryDateBetween(habitId, HabitEntryStatus.DONE, monday, monday.plusDays(6));
    }

    @Transactional(readOnly = true)
    public List<HabitEntryView> entries(Long habitId, LocalDate from, LocalDate to) {
        return entryRepository.findByHabitIdAndEntryDateBetweenOrderByEntryDate(habitId, from, to).stream()
                .map(HabitEntryView::of)
                .toList();
    }

    /** Pour le chargement à la demande : les ids viennent de lignes déjà filtrées par utilisateur. */
    @Transactional(readOnly = true)
    public Map<Long, RecurrenceView> recurrencesByIds(Collection<Long> ruleIds) {
        return recurrenceRuleRepository.findAllById(ruleIds).stream()
                .collect(Collectors.toMap(RecurrenceRuleEntity::getId, RecurrenceView::of));
    }

    @Transactional
    public HabitView create(Long userId, CreateHabitInput input) {
        requireSingleFrequency(input.recurrence(), input.timesPerWeek());
        HabitGoalType goalType = input.goalType() != null ? input.goalType()
                : input.trackingType() == null || input.trackingType() == HabitTrackingType.BINARY
                ? HabitGoalType.BINARY : HabitGoalType.AT_LEAST;

        Habit habit = new Habit(userId, input.name(), input.trackingType() == null ? HabitTrackingType.BINARY : input.trackingType());
        applyGoal(habit, goalType, input.targetValue(), input.unit());
        if (input.categoryId() != null) {
            habit.setCategory(ownedCategory(userId, input.categoryId()));
        }
        // Sans règle explicite, une habitude est quotidienne : le cas le plus courant, et un formulaire de moins.
        applyFrequency(habit, input.recurrence() != null
                ? input.recurrence().toDomain()
                : RecurrenceRule.daily(userTime.today(userId)), input.timesPerWeek());
        return HabitView.of(habitRepository.saveAndFlush(habit));
    }

    @Transactional
    public HabitView update(Long userId, Long habitId, UpdateHabitInput input) {
        requireSingleFrequency(input.recurrence(), input.timesPerWeek());
        Habit habit = habitRepository.findForUpdate(habitId, userId).orElseThrow(NotFoundException::new);
        if (input.name() != null) {
            habit.setName(input.name());
        }
        if (input.categoryId() != null) {
            habit.setCategory(ownedCategory(userId, input.categoryId()));
        }
        if (input.goalType() != null || input.targetValue() != null || input.unit() != null) {
            HabitGoalType goalType = input.goalType() != null ? input.goalType() : habit.getGoalType();
            Double target = input.targetValue() != null ? input.targetValue()
                    : habit.getTargetValue() == null ? null : habit.getTargetValue().doubleValue();
            applyGoal(habit, goalType, target, input.unit() != null ? input.unit() : habit.getUnit());
        }
        if (input.recurrence() != null || input.timesPerWeek() != null) {
            RecurrenceRule rule = input.recurrence() != null
                    ? input.recurrence().toDomain()
                    : RecurrenceRule.daily(habit.getRecurrenceRule() == null
                            ? userTime.today(userId)
                            : habit.getRecurrenceRule().getStartDate());
            RecurrenceRuleEntity previous = habit.getRecurrenceRule();
            applyFrequency(habit, rule, input.timesPerWeek());
            if (previous != null) {
                previous.supersedeBy(habit.getRecurrenceRule());   // règle immuable : l'historique garde sa version
            }
            habitRepository.flush();
            refreshStreak(habit, userTime.today(userId));
        }
        return HabitView.of(habit);
    }

    private static void requireSingleFrequency(RecurrenceInput recurrence, Integer timesPerWeek) {
        if (recurrence != null && timesPerWeek != null) {
            throw new InvalidInputException("Choisir une répétition ou un nombre de fois par semaine, pas les deux");
        }
    }

    /** N fois par semaine repose sur une règle quotidienne : tous les jours comptent, c'est le total qui est visé. */
    private void applyFrequency(Habit habit, RecurrenceRule rule, Integer timesPerWeek) {
        RecurrenceRule effectiveRule = timesPerWeek == null ? rule : RecurrenceRule.daily(rule.startDate());
        habit.setRecurrenceRule(recurrenceRuleRepository.save(RecurrenceRuleEntity.from(habit.getUserId(), effectiveRule)));
        habit.setTimesPerWeek(timesPerWeek == null ? null : timesPerWeek.shortValue());
    }

    private void applyGoal(Habit habit, HabitGoalType goalType, Double target, String unit) {
        habit.setGoalType(goalType);
        if (goalType == HabitGoalType.BINARY) {
            habit.setTrackingType(HabitTrackingType.BINARY);
            habit.setTargetValue(null);
            habit.setUnit(null);
            return;
        }
        if (target == null || target < 0 || (target == 0 && goalType != HabitGoalType.AT_MOST)) {
            throw new InvalidInputException("Cet objectif a besoin d'une valeur cible");
        }
        habit.setTrackingType(HabitTrackingType.QUANTITATIVE);
        habit.setTargetValue(BigDecimal.valueOf(target));
        habit.setUnit(goalType == HabitGoalType.DURATION ? DURATION_UNIT : unit);
    }

    /**
     * Le streak est recalculé depuis l'historique à chaque saisie, sous verrou : c'est le seul chemin qui reste
     * juste quand on recoche le même jour, qu'on décoche ou qu'on corrige un jour passé. Le batch emprunte le même chemin.
     *
     * @return l'entrée écrite, ou {@code null} quand la saisie du jour est retirée
     */
    @Transactional
    public HabitEntryView log(Long userId, Long habitId, LocalDate date, Boolean done, Double value, String note) {
        LocalDate today = userTime.today(userId);
        if (date.isAfter(today)) {
            throw new InvalidInputException("Impossible de renseigner un jour futur");
        }
        if (done == null && value == null) {
            throw new InvalidInputException("Il faut renseigner done ou value");
        }
        Habit habit = habitRepository.findForUpdate(habitId, userId).orElseThrow(NotFoundException::new);
        Optional<HabitEntry> existing = entryRepository.findByHabitIdAndEntryDate(habitId, date);

        // La journée n'est pas finie : décocher retire la saisie, c'est le batch qui constatera un éventuel manqué.
        if (Boolean.FALSE.equals(done) && date.equals(today)) {
            existing.ifPresent(entryRepository::delete);
            entryRepository.flush();
            refreshStreak(habit, today);
            return null;
        }

        HabitEntry entry = existing.orElseGet(() -> new HabitEntry(habit, date));
        BigDecimal number = value == null ? null : BigDecimal.valueOf(value);
        entry.recordByUser(habit.evaluate(done, number), number, note);
        HabitEntry saved = entryRepository.saveAndFlush(entry);
        refreshStreak(habit, today);
        return HabitEntryView.of(saved);
    }

    /** Idempotent : le batch peut l'appeler autant de fois qu'il veut. Toujours rejoué depuis l'historique. */
    public void refreshStreak(Habit habit, LocalDate today) {
        List<HabitArchivePeriod> periods = archivePeriodRepository.findByHabitId(habit.getId());
        Map<LocalDate, HabitEntryStatus> statuses = entryRepository.findByHabitIdOrderByEntryDate(habit.getId()).stream()
                .collect(Collectors.toMap(HabitEntry::getEntryDate, HabitEntry::getStatus));
        List<DayOutcome> outcomes = StreakReplay.outcomes(new StreakReplay.Input(today, statuses,
                date -> occursByRule(habit, date),
                date -> periods.stream().anyMatch(period -> period.covers(date)), habit.passesWithoutEntry(),
                habit.getTimesPerWeek() == null ? null : habit.getTimesPerWeek().intValue()));
        habit.applyStreak(streakService.recomputeFromHistory(outcomes));
    }

    private Habit owned(Long userId, Long habitId) {
        return habitRepository.findByIdAndUserId(habitId, userId).orElseThrow(NotFoundException::new);
    }

    private Category ownedCategory(Long userId, String categoryId) {
        return categoryRepository.findByIdAndUserId(GlobalId.decode("Category", categoryId), userId)
                .orElseThrow(NotFoundException::new);
    }
}
