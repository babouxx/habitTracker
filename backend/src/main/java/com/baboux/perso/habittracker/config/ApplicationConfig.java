package com.baboux.perso.habittracker.config;

import com.baboux.perso.habittracker.habit.StreakService;
import com.baboux.perso.habittracker.recurrence.RecurrenceEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
@EnableScheduling
public class ApplicationConfig {

    /**
     * Seule source de "maintenant" de l'application : jamais de {@code LocalDate.now()}/{@code Instant.now()}
     * sans argument (plan §6). Les tests le remplacent par une horloge figée.
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Le moteur reste un objet Java pur (aucune annotation Spring) : on le déclare ici. */
    @Bean
    RecurrenceEngine recurrenceEngine() {
        return new RecurrenceEngine();
    }

    @Bean
    StreakService streakService() {
        return new StreakService();
    }
}
