package com.baboux.perso.habittracker.habit;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RecurrenceRuleRepository extends JpaRepository<RecurrenceRuleEntity, Long> {
}
