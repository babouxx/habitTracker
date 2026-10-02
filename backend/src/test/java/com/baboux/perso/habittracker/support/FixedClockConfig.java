package com.baboux.perso.habittracker.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Fige "aujourd'hui" pour les tests d'intégration.
 *
 * Contrat (plan §6) : le code de production ne doit jamais appeler {@code LocalDate.now()} sans argument,
 * mais toujours passer par un bean {@link Clock} injecté. Ce bean {@code @Primary} remplace alors
 * celui de la configuration de production.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FixedClockConfig {

    public static final ZoneId ZONE = ZoneId.of("Europe/Paris");
    public static final LocalDate TODAY = LocalDate.of(2026, 3, 15);

    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(ZonedDateTime.of(TODAY.atTime(9, 0), ZONE).toInstant(), ZONE);
    }
}
