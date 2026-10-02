package com.baboux.perso.habittracker.support;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base commune des tests d'intégration : un seul conteneur PostgreSQL 17 partagé par
 * toutes les classes (démarré une fois pour la JVM, pas une fois par classe).
 *
 * {@code @ServiceConnection} branche automatiquement la datasource Spring sur le conteneur,
 * donc aucune propriété {@code spring.datasource.*} n'est nécessaire dans les tests.
 *
 * Prérequis : Docker doit tourner sur la machine.
 */
public abstract class AbstractPostgresIT {

    @ServiceConnection
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }
}
