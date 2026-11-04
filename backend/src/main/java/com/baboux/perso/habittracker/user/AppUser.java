package com.baboux.perso.habittracker.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Compte utilisateur. Volontairement découplé de Spring Security (n'implémente pas UserDetails) :
 * l'authentification vérifie le hash puis émet un JWT dont le {@code sub} est l'id.
 *
 * <p>theme et created_at ont une valeur par défaut en base ; ils seront mappés quand un besoin apparaîtra.
 */
@Entity
@Table(name = "app_user")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "citext", nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    /** Valeur par défaut portée par la base. */
    @Column(nullable = false, insertable = false, updatable = false)
    private String timezone;

    public AppUser(String email, String passwordHash) {
        this.email = email;
        this.passwordHash = passwordHash;
    }
}
