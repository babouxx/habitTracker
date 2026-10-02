package com.baboux.perso.habittracker.security;

import com.baboux.perso.habittracker.support.AbstractPostgresIT;
import com.baboux.perso.habittracker.support.AuthSupport;
import com.baboux.perso.habittracker.support.AuthSupport.Tokens;
import com.baboux.perso.habittracker.support.IntegrationTest;
import com.baboux.perso.habittracker.support.Json;
import com.baboux.perso.habittracker.support.TestDatabase;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static com.baboux.perso.habittracker.support.AuthSupport.DEFAULT_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tâche 2.1 — JWT stateless (plan §8).
 *
 * <p>Couvre les 3 cas du "Fait quand" : endpoint public sans token → OK ; endpoint protégé sans token
 * ou avec un mauvais token → 401 ; endpoint protégé avec un token valide → accès.
 * Plus la rotation du refresh token (hash SHA-256 en base, un refresh token ne sert qu'une fois).
 *
 * <p>Contrat : voir {@link AuthSupport}. Tout ce qui n'est pas {@code /api/auth/**} (ni {@code /actuator/health})
 * exige un access token valide. L'endpoint protégé utilisé ici est déclaré par le test lui-même
 * ({@link ProtectedTestController}), pour ne dépendre d'aucun contrôleur métier.
 */
@IntegrationTest
class AuthFlowIT extends AbstractPostgresIT {

    private static final String PROTECTED = "/api/test/protected";
    private static final String EMAIL = "baptiste@test.dev";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    TestDatabase db;

    @TestConfiguration(proxyBeanMethods = false)
    static class ProtectedEndpointConfig {
        @Bean
        ProtectedTestController protectedTestController() {
            return new ProtectedTestController();
        }
    }

    @RestController
    static class ProtectedTestController {
        @GetMapping(PROTECTED)
        String whoAmI(Authentication authentication) {
            return authentication.getName();
        }
    }

    @BeforeEach
    void cleanDatabase() {
        db = new TestDatabase(jdbc);
        db.truncateAll();
    }

    private ResultActions callProtected(String authorizationHeader) throws Exception {
        var request = get(PROTECTED);
        if (authorizationHeader != null) {
            request.header(HttpHeaders.AUTHORIZATION, authorizationHeader);
        }
        return mvc.perform(request);
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(Json.of(Map.of("refreshToken", refreshToken))));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(Json.of(Map.of("email", email, "password", password))));
    }

    @Nested
    class Register {

        @Test
        void isPublicAndStoresABcryptHash() throws Exception {
            AuthSupport.register(mvc, EMAIL, DEFAULT_PASSWORD);

            String hash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE email = ?", String.class, EMAIL);
            assertThat(hash).as("jamais le mot de passe en clair").isNotEqualTo(DEFAULT_PASSWORD).startsWith("$2");
        }

        @Test
        void rejectsAnAlreadyUsedEmail() throws Exception {
            AuthSupport.register(mvc, EMAIL, DEFAULT_PASSWORD);

            mvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(Json.of(Map.of("email", EMAIL, "password", "another-password"))))
                    .andExpect(status().is4xxClientError());
            assertThat(db.count("SELECT count(*) FROM app_user")).isEqualTo(1);
        }

        @Test
        void rejectsInvalidInput() throws Exception {
            mvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(Json.of(Map.of("email", "pas-un-email", "password", ""))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    class Login {

        @BeforeEach
        void registerUser() throws Exception {
            AuthSupport.register(mvc, EMAIL, DEFAULT_PASSWORD);
        }

        @Test
        void returnsAJwtAccessTokenAndARefreshToken() throws Exception {
            Tokens tokens = AuthSupport.login(mvc, EMAIL, DEFAULT_PASSWORD);

            assertThat(tokens.accessToken().split("\\.")).as("un JWT a 3 parties").hasSize(3);
            assertThat(tokens.refreshToken()).isNotBlank().isNotEqualTo(tokens.accessToken());
        }

        @Test
        void accessTokenLivesFifteenMinutes() throws Exception {
            Tokens tokens = AuthSupport.login(mvc, EMAIL, DEFAULT_PASSWORD);

            String payload = new String(Base64.getUrlDecoder().decode(tokens.accessToken().split("\\.")[1]), StandardCharsets.UTF_8);
            Number iat = JsonPath.read(payload, "$.iat");
            Number exp = JsonPath.read(payload, "$.exp");
            assertThat(exp.longValue() - iat.longValue()).isEqualTo(15 * 60);
        }

        @Test
        void wrongPasswordIsRejected() throws Exception {
            login(EMAIL, "wrong-password").andExpect(status().isUnauthorized());
        }

        @Test
        void unknownEmailIsRejectedTheSameWay() throws Exception {
            login("nobody@test.dev", DEFAULT_PASSWORD).andExpect(status().isUnauthorized());
        }

        @Test
        void refreshTokenIsStoredAsAHashOnly() throws Exception {
            Tokens tokens = AuthSupport.login(mvc, EMAIL, DEFAULT_PASSWORD);

            assertThat(db.count("SELECT count(*) FROM refresh_token")).isEqualTo(1);
            assertThat(db.count("SELECT count(*) FROM refresh_token WHERE token_hash = ?", tokens.refreshToken()))
                    .as("le refresh token ne doit jamais être stocké en clair").isZero();
        }
    }

    @Nested
    class ProtectedEndpoint {

        @Test
        void withoutTokenIsUnauthorized() throws Exception {
            callProtected(null).andExpect(status().isUnauthorized());
        }

        @Test
        void withGarbageTokenIsUnauthorized() throws Exception {
            callProtected("Bearer not-a-jwt").andExpect(status().isUnauthorized());
        }

        @Test
        void withTamperedTokenIsUnauthorized() throws Exception {
            Tokens tokens = AuthSupport.registerAndLogin(mvc, EMAIL);
            String token = tokens.accessToken();
            char last = token.charAt(token.length() - 1);
            String tampered = token.substring(0, token.length() - 1) + (last == 'A' ? 'B' : 'A');

            callProtected("Bearer " + tampered).andExpect(status().isUnauthorized());
        }

        @Test
        void withRefreshTokenInsteadOfAccessTokenIsUnauthorized() throws Exception {
            Tokens tokens = AuthSupport.registerAndLogin(mvc, EMAIL);

            callProtected("Bearer " + tokens.refreshToken()).andExpect(status().isUnauthorized());
        }

        @Test
        void withValidTokenIsAccessible() throws Exception {
            Tokens tokens = AuthSupport.registerAndLogin(mvc, EMAIL);

            callProtected(AuthSupport.bearer(tokens)).andExpect(status().isOk());
        }
    }

    @Nested
    class Refresh {

        @Test
        void returnsANewWorkingPairOfTokens() throws Exception {
            Tokens first = AuthSupport.registerAndLogin(mvc, EMAIL);

            Tokens second = AuthSupport.readTokens(refresh(first.refreshToken()).andExpect(status().isOk()).andReturn());

            assertThat(second.refreshToken()).as("rotation : nouveau refresh token").isNotEqualTo(first.refreshToken());
            callProtected(AuthSupport.bearer(second)).andExpect(status().isOk());
        }

        @Test
        void aRefreshTokenCanOnlyBeUsedOnce() throws Exception {
            Tokens first = AuthSupport.registerAndLogin(mvc, EMAIL);
            refresh(first.refreshToken()).andExpect(status().isOk());

            refresh(first.refreshToken()).andExpect(status().isUnauthorized());
        }

        /** Détection de vol basique (plan §8) : si un token déjà utilisé revient, toute la famille est révoquée. */
        @Test
        void reuseOfAnOldRefreshTokenRevokesTheRotatedOneToo() throws Exception {
            Tokens first = AuthSupport.registerAndLogin(mvc, EMAIL);
            Tokens second = AuthSupport.readTokens(refresh(first.refreshToken()).andExpect(status().isOk()).andReturn());

            refresh(first.refreshToken()).andExpect(status().isUnauthorized());

            refresh(second.refreshToken()).andExpect(status().isUnauthorized());
        }

        @Test
        void unknownRefreshTokenIsRejected() throws Exception {
            refresh("does-not-exist").andExpect(status().isUnauthorized());
        }

        @Test
        void accessTokenCannotBeUsedAsRefreshToken() throws Exception {
            Tokens tokens = AuthSupport.registerAndLogin(mvc, EMAIL);

            refresh(tokens.accessToken()).andExpect(status().isUnauthorized());
        }
    }
}
