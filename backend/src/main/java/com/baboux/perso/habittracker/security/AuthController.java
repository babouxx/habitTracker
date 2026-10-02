package com.baboux.perso.habittracker.security;

import com.baboux.perso.habittracker.security.AuthDtos.LoginRequest;
import com.baboux.perso.habittracker.security.AuthDtos.RefreshRequest;
import com.baboux.perso.habittracker.security.AuthDtos.RegisterRequest;
import com.baboux.perso.habittracker.security.AuthDtos.TokenResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Hors GraphQL (plan §5) : plus simple à sécuriser au niveau HTTP. Tout en POST + corps JSON,
 * jamais de mot de passe ou de token dans l'URL (qui finirait dans les logs et l'historique).
 */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request.email(), request.password());
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }

    @PostMapping("/refresh")
    TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }
}
