package com.baboux.perso.habittracker.occurrence;

import com.baboux.perso.habittracker.task.RecurrenceRuleEntity;
import com.baboux.perso.habittracker.task.Task;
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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Occurrence matérialisée. Seul le job Batch (et une mutation explicite de l'utilisateur) en crée :
 * une lecture n'écrit jamais (plan §2.1).
 */
@Entity
@Table(name = "task_occurrence")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TaskOccurrence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    private Task task;

    /** Version de la règle qui a produit cette ligne. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurrence_rule_id", updatable = false)
    private RecurrenceRuleEntity recurrenceRule;

    /** Dénormalisé pour la vue "Aujourd'hui". */
    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "occurrence_date", nullable = false, updatable = false)
    private LocalDate occurrenceDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "occurrence_status", nullable = false)
    private OccurrenceStatus status = OccurrenceStatus.PENDING;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void markAs(OccurrenceStatus newStatus) {
        this.status = newStatus;
    }
}
