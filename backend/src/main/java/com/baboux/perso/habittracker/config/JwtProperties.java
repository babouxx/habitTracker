package com.baboux.perso.habittracker.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

/**
 * Plan §8 : JWT HS256, access token 15 min, refresh token avec rotation.
 * {@code secret} vient de {@code JWT_SECRET} (base64, généré par {@code openssl rand -base64 48}),
 * sans valeur par défaut : l'application refuse de démarrer s'il manque.
 */
@Validated
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(
        @NotBlank String secret,
        @DefaultValue("habittracker") @NotBlank String issuer,
        @DefaultValue("15") @Positive int expirationMinutes,
        @DefaultValue("30") @Positive int refreshExpirationDays
) {

    private static final int MIN_HS256_KEY_BYTES = 32;

    public SecretKey secretKey() {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(secret);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("security.jwt.secret (JWT_SECRET) doit être encodé en base64", e);
        }
        if (bytes.length < MIN_HS256_KEY_BYTES) {
            throw new IllegalStateException("security.jwt.secret (JWT_SECRET) trop court : "
                    + bytes.length + " octets, " + MIN_HS256_KEY_BYTES + " minimum pour HS256");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
