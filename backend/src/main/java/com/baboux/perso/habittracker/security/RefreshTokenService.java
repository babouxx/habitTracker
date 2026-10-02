package com.baboux.perso.habittracker.security;

import com.baboux.perso.habittracker.config.JwtProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Refresh tokens opaques (pas des JWT) avec rotation à chaque usage (plan §8).
 *
 * <p>SHA-256 et pas BCrypt : le token est une valeur aléatoire de 256 bits, impossible à deviner par force brute,
 * donc un hash rapide suffit — et il permet de retrouver la ligne par simple égalité.
 */
@Service
class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository repository;
    private final Clock clock;
    private final Duration ttl;

    RefreshTokenService(RefreshTokenRepository repository, Clock clock, JwtProperties properties) {
        this.repository = repository;
        this.clock = clock;
        this.ttl = Duration.ofDays(properties.refreshExpirationDays());
    }

    /** Nouveau login : nouvelle famille de tokens. */
    @Transactional
    String startSession(long userId) {
        return issue(userId, UUID.randomUUID());
    }

    /**
     * Consomme un refresh token et en émet un nouveau dans la même famille.
     * Un token déjà consommé qui revient signale un vol probable : toute la famille est révoquée.
     * {@code noRollbackFor} : cette révocation doit être enregistrée même si on répond 401.
     */
    @Transactional(noRollbackFor = AuthException.class)
    Rotation rotate(String rawToken) {
        RefreshToken token = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(AuthException::invalidRefreshToken);
        Instant now = clock.instant();
        if (token.isRevoked()) {
            repository.revokeFamily(token.getFamilyId(), now);
            throw AuthException.invalidRefreshToken();
        }
        if (token.isExpired(now)) {
            throw AuthException.invalidRefreshToken();
        }
        token.revoke(now);
        return new Rotation(token.getUserId(), issue(token.getUserId(), token.getFamilyId()));
    }

    private String issue(long userId, UUID familyId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        repository.save(new RefreshToken(userId, familyId, hash(rawToken), now, now.plus(ttl)));
        return rawToken;
    }

    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 est garanti par toute JVM", e);
        }
    }

    record Rotation(long userId, String refreshToken) {
    }
}
