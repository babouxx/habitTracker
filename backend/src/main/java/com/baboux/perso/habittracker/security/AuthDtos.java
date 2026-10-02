package com.baboux.perso.habittracker.security;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps JSON de {@code /api/auth/**}. */
final class AuthDtos {

    private AuthDtos() {
    }

    /** 72 caractères max : BCrypt ignore silencieusement tout ce qui dépasse 72 octets. */
    record RegisterRequest(@NotBlank @Email String email, @NotBlank @Size(min = 8, max = 72) String password) {
    }

    record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    record RefreshRequest(@NotBlank String refreshToken) {
    }

    /** {@code expiresIn} en secondes, pour que le client sache quand rafraîchir sans décoder le JWT. */
    record TokenResponse(String accessToken, String refreshToken, long expiresIn) {
    }
}
