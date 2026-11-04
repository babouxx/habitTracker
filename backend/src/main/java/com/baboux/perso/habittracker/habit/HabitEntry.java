package com.baboux.perso.habittracker.habit;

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
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "habit_entry")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HabitEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "habit_id", nullable = false, updatable = false)
    private Habit habit;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "entry_date", nullable = false, updatable = false)
    private LocalDate entryDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "habit_entry_status", nullable = false)
    private HabitEntryStatus status;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(columnDefinition = "habit_entry_source", nullable = false)
    private HabitEntrySource source;

    private BigDecimal value;

    private String note;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public HabitEntry(Habit habit, LocalDate entryDate) {
        this.habit = habit;
        this.userId = habit.getUserId();
        this.entryDate = entryDate;
    }

    /** Une saisie de l'utilisateur prend le pas sur ce que le batch a pu écrire pour ce jour. */
    public void recordByUser(HabitEntryStatus newStatus, BigDecimal newValue, String newNote) {
        status = newStatus;
        source = HabitEntrySource.USER;
        if (newValue != null) {
            value = newValue;
        }
        if (newNote != null) {
            note = newNote;
        }
    }
}
