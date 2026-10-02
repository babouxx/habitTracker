package com.baboux.perso.habittracker.security;

import com.baboux.perso.habittracker.security.AuthDtos.TokenResponse;
import com.baboux.perso.habittracker.user.AppUser;
import com.baboux.perso.habittracker.user.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;
    private final boolean registrationEnabled;
    /** Hash factice comparé quand l'email est inconnu, pour que la réponse prenne le même temps. */
    private final String dummyHash;

    AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                RefreshTokenService refreshTokens, @Value("${app.registration.enabled}") boolean registrationEnabled) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.registrationEnabled = registrationEnabled;
        this.dummyHash = passwordEncoder.encode("timing-attack-padding");
    }

    @Transactional
    void register(String email, String password) {
        if (!registrationEnabled) {
            throw AuthException.registrationClosed();
        }
        String normalizedEmail = normalize(email);
        if (users.existsByEmail(normalizedEmail)) {
            throw AuthException.emailAlreadyUsed();
        }
        try {
            users.saveAndFlush(new AppUser(normalizedEmail, passwordEncoder.encode(password)));
        } catch (DataIntegrityViolationException e) { // deux inscriptions simultanées : la contrainte UNIQUE tranche
            throw AuthException.emailAlreadyUsed();
        }
    }

    @Transactional
    TokenResponse login(String email, String password) {
        Optional<AppUser> user = users.findByEmail(normalize(email));
        boolean passwordMatches = passwordEncoder.matches(password, user.map(AppUser::getPasswordHash).orElse(dummyHash));
        if (user.isEmpty() || !passwordMatches) {
            throw AuthException.invalidCredentials(); // même réponse si l'email est inconnu : pas d'énumération de comptes
        }
        long userId = user.get().getId();
        return tokens(userId, refreshTokens.startSession(userId));
    }

    TokenResponse refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(refreshToken);
        return tokens(rotation.userId(), rotation.refreshToken());
    }

    private TokenResponse tokens(long userId, String refreshToken) {
        return new TokenResponse(jwtService.createAccessToken(userId), refreshToken, jwtService.accessTokenTtl().toSeconds());
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
