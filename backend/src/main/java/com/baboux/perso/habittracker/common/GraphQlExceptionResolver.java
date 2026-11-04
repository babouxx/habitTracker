package com.baboux.perso.habittracker.common;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import jakarta.validation.ConstraintViolationException;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindException;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Traduit les exceptions en {@code extensions.code} (plan §5). Tout ce qui n'est pas listé ici retombe
 * sur le traitement par défaut de Spring : "INTERNAL_ERROR", sans message ni stack trace côté client.
 */
@Component
class GraphQlExceptionResolver extends DataFetcherExceptionResolverAdapter {

    @Override
    protected GraphQLError resolveToSingleError(Throwable exception, DataFetchingEnvironment environment) {
        return switch (exception) {
            case NotFoundException e -> error(environment, ErrorType.NOT_FOUND, "NOT_FOUND", e.getMessage());
            case InvalidInputException e -> error(environment, ErrorType.BAD_REQUEST, "VALIDATION", e.getMessage());
            case ConstraintViolationException e -> error(environment, ErrorType.BAD_REQUEST, "VALIDATION",
                    e.getConstraintViolations().stream()
                            .map(violation -> violation.getPropertyPath() + " : " + violation.getMessage())
                            .sorted()
                            .collect(Collectors.joining(", ")));
            case BindException e -> error(environment, ErrorType.BAD_REQUEST, "VALIDATION", "Entrée invalide");
            case AuthenticationException e -> error(environment, ErrorType.UNAUTHORIZED, "UNAUTHENTICATED", "Authentification requise");
            case AccessDeniedException e -> error(environment, ErrorType.FORBIDDEN, "FORBIDDEN", "Accès refusé");
            default -> null;
        };
    }

    /** {@code type} remplace la classification par défaut, qui exposerait "DataFetchingException" au client. */
    private GraphQLError error(DataFetchingEnvironment environment, ErrorType type, String code, String message) {
        return GraphqlErrorBuilder.newError(environment)
                .errorType(type)
                .message(message)
                .extensions(Map.of("code", code))
                .build();
    }
}
