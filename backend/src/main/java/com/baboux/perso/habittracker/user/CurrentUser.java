package com.baboux.perso.habittracker.user;

import org.springframework.security.oauth2.jwt.Jwt;

public final class CurrentUser {

    private CurrentUser() {
    }

    /** Le claim {@code sub} porte l'id utilisateur (cf. JwtService). */
    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
