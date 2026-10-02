package com.baboux.perso.habittracker.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrat REST d'authentification (plan §5 et §8) :
 * <pre>
 * POST /api/auth/register  {"email", "password"}   -> 2xx
 * POST /api/auth/login     {"email", "password"}   -> 200 {"accessToken", "refreshToken"}
 * POST /api/auth/refresh   {"refreshToken"}        -> 200 {"accessToken", "refreshToken"} (nouveau couple, rotation)
 * </pre>
 * L'access token s'envoie ensuite dans l'en-tête {@code Authorization: Bearer <accessToken>}.
 */
public final class AuthSupport {

    public static final String DEFAULT_PASSWORD = "Sup3r-Secret-Password";

    private AuthSupport() {
    }

    public record Tokens(String accessToken, String refreshToken) {
    }

    public static void register(MockMvc mvc, String email, String password) throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Json.of(Map.of("email", email, "password", password))))
                .andExpect(status().is2xxSuccessful());
    }

    public static Tokens login(MockMvc mvc, String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(Json.of(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return readTokens(result);
    }

    /** Crée un compte et renvoie ses tokens : raccourci pour les tests qui ont juste besoin d'être connectés. */
    public static Tokens registerAndLogin(MockMvc mvc, String email) throws Exception {
        register(mvc, email, DEFAULT_PASSWORD);
        return login(mvc, email, DEFAULT_PASSWORD);
    }

    public static Tokens readTokens(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        return new Tokens(JsonPath.read(body, "$.accessToken"), JsonPath.read(body, "$.refreshToken"));
    }

    public static String bearer(Tokens tokens) {
        return "Bearer " + tokens.accessToken();
    }
}
