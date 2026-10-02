package com.baboux.perso.habittracker.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    /** L'email est normalisé en minuscules avant l'appel ; la colonne CITEXT reste le filet de sécurité. */
    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);
}
