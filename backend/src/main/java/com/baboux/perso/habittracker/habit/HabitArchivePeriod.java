package com.baboux.perso.habittracker.habit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** De {@code archivedOn} inclus à {@code restoredOn} exclu ; sans {@code restoredOn}, l'habitude est toujours archivée. */
@Entity
@Table(name = "habit_archive_period")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HabitArchivePeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "habit_id", nullable = false, updatable = false)
    private Long habitId;

    @Column(name = "archived_on", nullable = false, updatable = false)
    private LocalDate archivedOn;

    @Column(name = "restored_on")
    private LocalDate restoredOn;

    public HabitArchivePeriod(Long habitId, LocalDate archivedOn) {
        this.habitId = habitId;
        this.archivedOn = archivedOn;
    }

    public void restoreOn(LocalDate date) {
        this.restoredOn = date;
    }

    public boolean covers(LocalDate day) {
        return !day.isBefore(archivedOn) && (restoredOn == null || day.isBefore(restoredOn));
    }
}
