package com.baboux.perso.habittracker.support;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Exécute des requêtes GraphQL sur {@code POST /graphql} à travers toute la chaîne HTTP
 * (filtres de sécurité compris), via MockMvc.
 *
 * Contrat d'erreur (plan §5) : chaque erreur GraphQL porte un {@code extensions.code} parmi
 * {@code NOT_FOUND}, {@code VALIDATION}, {@code UNAUTHENTICATED}, {@code FORBIDDEN}.
 */
public final class GraphQlSupport {

    private final MockMvc mvc;

    public GraphQlSupport(MockMvc mvc) {
        this.mvc = mvc;
    }

    public Response execute(String document, String bearerToken) throws Exception {
        return execute(document, Map.of(), bearerToken);
    }

    public Response execute(String document, Map<String, Object> variables, String bearerToken) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", document);
        body.put("variables", variables);

        MockHttpServletRequestBuilder request = post("/graphql")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(Json.of(body));
        if (bearerToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, bearerToken);
        }

        MvcResult result = mvc.perform(request).andReturn();
        // Spring GraphQL (MVC) répond de façon asynchrone : il faut rejouer le dispatch pour lire la réponse.
        if (result.getRequest().isAsyncStarted()) {
            result = mvc.perform(asyncDispatch(result)).andReturn();
        }
        return new Response(result.getResponse().getStatus(),
                result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    public record Response(int httpStatus, String body) {

        public <T> T path(String jsonPath) {
            return JsonPath.read(body, jsonPath);
        }

        public boolean hasPath(String jsonPath) {
            try {
                JsonPath.read(body, jsonPath);
                return true;
            } catch (PathNotFoundException e) {
                return false;
            }
        }

        public List<Object> errors() {
            if (body == null || body.isBlank() || !hasPath("$.errors")) {
                return List.of();
            }
            return path("$.errors");
        }

        public List<String> errorCodes() {
            if (errors().isEmpty()) {
                return List.of();
            }
            return path("$.errors[*].extensions.code");
        }

        public Response assertNoErrors() {
            assertThat(httpStatus).as("statut HTTP, corps = %s", body).isEqualTo(200);
            assertThat(errors()).as("erreurs GraphQL inattendues").isEmpty();
            return this;
        }

        public Response assertErrorCode(String code) {
            assertThat(errorCodes()).as("codes d'erreur GraphQL, corps = %s", body).contains(code);
            return this;
        }

        /**
         * Un appel non authentifié est rejeté soit dès le filtre HTTP (401), soit par GraphQL
         * avec le code UNAUTHENTICATED : les deux sont acceptables, l'important est qu'aucune donnée ne sorte.
         */
        public Response assertUnauthenticated() {
            if (httpStatus == 401) {
                return this;
            }
            assertErrorCode("UNAUTHENTICATED");
            return this;
        }

        /** Rejet d'une requête par une règle de validation (profondeur, complexité, introspection...). */
        public Response assertRejected() {
            if (httpStatus >= 400) {
                return this;
            }
            assertThat(errors()).as("la requête aurait dû être rejetée, corps = %s", body).isNotEmpty();
            assertThat(hasPath("$.data") && path("$.data") != null)
                    .as("aucune donnée ne doit être renvoyée, corps = %s", body).isFalse();
            return this;
        }
    }
}
