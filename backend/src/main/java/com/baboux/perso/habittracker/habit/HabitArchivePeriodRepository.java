package com.baboux.perso.habittracker.habit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface HabitArchivePeriodRepository extends JpaRepository<HabitArchivePeriod, Long> {

    Optional<HabitArchivePeriod> findByHabitIdAndRestoredOnIsNull(Long habitId);

    List<HabitArchivePeriod> findByHabitId(Long habitId);
}
