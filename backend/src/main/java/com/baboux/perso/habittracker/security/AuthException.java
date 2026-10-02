package com.baboux.perso.habittracker.security;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Erreur d'authentification avec son statut HTTP. Les messages ne révèlent jamais si un compte existe. */
@Getter
public class AuthException extends RuntimeException {

    private final HttpStatus status;

    private AuthException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    static AuthException invalidCredentials() {
        return new AuthException(HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect");
    }

    static AuthException invalidRefreshToken() {
        return new AuthException(HttpStatus.UNAUTHORIZED, "Refresh token invalide");
    }

    static AuthException emailAlreadyUsed() {
        return new AuthException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
    }

    static AuthException registrationClosed() {
        return new AuthException(HttpStatus.FORBIDDEN, "Les inscriptions sont fermées");
    }
}
