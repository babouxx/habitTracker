package com.baboux.perso.habittracker.habit;

import com.baboux.perso.habittracker.category.Category;
import com.baboux.perso.habittracker.common.InvalidInputException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "habit")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Habit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurrence_rule_id")
    private RecurrenceRuleEntity recurrenceRule;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "tracking_type", columnDefinition = "habit_tracking_type", nullable = false)
    private HabitTrackingType trackingType;

    @Enumerated(EnumType.STRING)
    @Column(name = "goal_type", nullable = false)
    private HabitGoalType goalType = HabitGoalType.BINARY;

    /** null : suit la règle de récurrence. Sinon la règle est quotidienne et c'est le total de la semaine qui compte. */
    @Column(name = "times_per_week")
    private Short timesPerWeek;

    @Column(name = "target_value")
    private BigDecimal targetValue;

    private String unit;

    @Column(name = "current_streak", nullable = false)
    private int currentStreak;

    @Column(name = "best_streak", nullable = false)
    private int bestStreak;

    @Column(name = "streak_freeze_stock", nullable = false)
    private short streakFreezeStock;

    @Column(name = "streak_days_since_last_freeze", nullable = false)
    private short streakDaysSinceLastFreeze;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Habit(Long userId, String name, HabitTrackingType trackingType) {
        this.userId = userId;
        this.name = name;
        this.trackingType = trackingType;
    }

    public boolean isWeekly() {
        return timesPerWeek != null;
    }

    /** Le streak se compte en jours pour une habitude quotidienne, en semaines pour N fois par semaine. */
    public boolean tracksStreak() {
        return isWeekly() || (recurrenceRule != null && recurrenceRule.getType() == StoredRecurrenceType.DAILY);
    }

    /** Une limite à ne pas dépasser est tenue tant que rien ne dit le contraire. */
    public boolean passesWithoutEntry() {
        return goalType == HabitGoalType.AT_MOST;
    }

    /** Traduit une saisie en réussite ou échec selon l'objectif. */
    HabitEntryStatus evaluate(Boolean done, BigDecimal value) {
        if (goalType == HabitGoalType.BINARY || (Boolean.FALSE.equals(done) && value == null)) {
            return Boolean.FALSE.equals(done) ? HabitEntryStatus.MISSED : HabitEntryStatus.DONE;
        }
        if (value == null) {
            throw new InvalidInputException("Cette habitude attend une valeur");
        }
        int comparison = value.compareTo(targetValue);
        boolean reached = goalType == HabitGoalType.AT_MOST ? comparison <= 0 : comparison >= 0;
        return reached ? HabitEntryStatus.DONE : HabitEntryStatus.MISSED;
    }

    /** Part de l'objectif atteinte un jour donné, entre 0 et 1 ; {@code entry} est null sans saisie. */
    public double completion(HabitEntry entry) {
        if (entry == null) {
            return passesWithoutEntry() ? 1 : 0;
        }
        if (entry.getStatus() == HabitEntryStatus.DONE) {
            return 1;
        }
        boolean partial = entry.getValue() != null && goalType != HabitGoalType.AT_MOST && goalType != HabitGoalType.BINARY;
        return partial ? Math.min(entry.getValue().doubleValue() / targetValue.doubleValue(), 1) : 0;
    }

    public StreakState streakState() {
        return new StreakState(currentStreak, bestStreak, streakFreezeStock, streakDaysSinceLastFreeze);
    }

    public void applyStreak(StreakState state) {
        currentStreak = state.currentStreak();
        bestStreak = state.bestStreak();
        streakFreezeStock = (short) state.freezeStock();
        streakDaysSinceLastFreeze = (short) state.daysSinceLastFreeze();
    }
}
