package com.baboux.perso.habittracker.habit;

import com.baboux.perso.habittracker.recurrence.RecurrenceRule;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Persistance d'une règle de récurrence. Séparée de {@link RecurrenceRule} parce que le package
 * {@code recurrence} doit rester sans aucune dépendance JPA (tâche 1.1) : on convertit avec {@link #toDomain()}.
 *
 * <p>Immuable par conception (plan §4.3) : pas de setter, une modification crée une nouvelle règle
 * et renseigne {@code superseded_by_id} sur l'ancienne.
 */
@Entity
@Table(name = "recurrence_rule")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecurrenceRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "recurrence_type", nullable = false)
    private StoredRecurrenceType type;

    @Column(name = "interval_days")
    private Integer intervalDays;

    /** Numérotation ISO : lundi = 1 ... dimanche = 7. */
    @Column(name = "days_of_week", columnDefinition = "smallint[]")
    private Short[] daysOfWeek;

    @Column(name = "month_day")
    private Short monthDay;

    @Column(name = "month_week_ordinal")
    private Short monthWeekOrdinal;

    @Column(name = "month_week_day")
    private Short monthWeekDay;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "occurrence_count")
    private Integer occurrenceCount;

    @Column(name = "superseded_by_id")
    private Long supersededById;

    /** Seule évolution autorisée : la version suivante, l'ancienne reste pour l'historique. */
    void supersedeBy(RecurrenceRuleEntity next) {
        supersededById = next.getId();
    }

    public static RecurrenceRuleEntity from(Long userId, RecurrenceRule rule) {
        RecurrenceRuleEntity entity = new RecurrenceRuleEntity();
        entity.userId = userId;
        entity.type = switch (rule.type()) {
            case DAILY -> StoredRecurrenceType.DAILY;
            case WEEKLY -> StoredRecurrenceType.WEEKLY;
            case MONTHLY_FIXED_DAY, MONTHLY_WEEKDAY -> StoredRecurrenceType.MONTHLY;
            case CUSTOM -> StoredRecurrenceType.CUSTOM;
        };
        entity.intervalDays = rule.intervalDays();
        if (rule.daysOfWeek() != null) {
            entity.daysOfWeek = rule.daysOfWeek().stream()
                    .map(day -> (short) day.getValue())
                    .sorted()
                    .toArray(Short[]::new);
        }
        entity.monthDay = rule.monthDay() == null ? null : rule.monthDay().shortValue();
        entity.monthWeekOrdinal = rule.monthWeekOrdinal() == null ? null : rule.monthWeekOrdinal().shortValue();
        entity.monthWeekDay = rule.monthWeekDay() == null ? null : (short) rule.monthWeekDay().getValue();
        entity.startDate = rule.startDate();
        entity.endDate = rule.endDate();
        entity.occurrenceCount = rule.occurrenceCount();
        return entity;
    }

    public RecurrenceRule toDomain() {
        RecurrenceRule rule = switch (type) {
            case DAILY -> RecurrenceRule.daily(startDate);
            case WEEKLY -> RecurrenceRule.weekly(startDate,
                    Arrays.stream(daysOfWeek).map(DayOfWeek::of).collect(Collectors.toSet()));
            case MONTHLY -> monthDay != null
                    ? RecurrenceRule.monthlyOnDay(startDate, monthDay)
                    : RecurrenceRule.monthlyOnWeekday(startDate, monthWeekOrdinal, DayOfWeek.of(monthWeekDay));
            case CUSTOM -> RecurrenceRule.everyNDays(startDate, intervalDays);
        };
        if (endDate != null) {
            rule = rule.withEndDate(endDate);
        }
        if (occurrenceCount != null) {
            rule = rule.withOccurrenceCount(occurrenceCount);
        }
        return rule;
    }
}
