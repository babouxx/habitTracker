package com.baboux.perso.habittracker.config;

import graphql.analysis.MaxQueryComplexityInstrumentation;
import graphql.analysis.MaxQueryDepthInstrumentation;
import graphql.execution.instrumentation.Instrumentation;
import graphql.introspection.Introspection;
import graphql.scalars.ExtendedScalars;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;
import org.springframework.graphql.server.WebGraphQlInterceptor;

@Configuration
public class GraphQlConfig {

    /** Plan §5 et §8 : une requête abusive est refusée avant toute exécution. */
    private static final int MAX_QUERY_DEPTH = 10;
    private static final int MAX_QUERY_COMPLEXITY = 200;

    @Bean
    public RuntimeWiringConfigurer runtimeWiringConfigurer() {
        return wiringBuilder -> wiringBuilder
                .scalar(ExtendedScalars.DateTime)
                .scalar(ExtendedScalars.Date);
    }

    /**
     * Par requête plutôt que via {@code spring.graphql.schema.introspection.enabled} : cette propriété bascule
     * un interrupteur statique, global à la JVM, que rien ne rétablit pour un autre contexte Spring.
     */
    @Bean
    @Profile("!dev")
    WebGraphQlInterceptor introspectionDisablingInterceptor() {
        return (request, chain) -> {
            request.configureExecutionInput((input, builder) -> builder
                    .graphQLContext(context -> context.put(Introspection.INTROSPECTION_DISABLED, true))
                    .build());
            return chain.next(request);
        };
    }

    @Bean
    Instrumentation maxQueryDepthInstrumentation() {
        return new MaxQueryDepthInstrumentation(MAX_QUERY_DEPTH);
    }

    @Bean
    Instrumentation maxQueryComplexityInstrumentation() {
        return new MaxQueryComplexityInstrumentation(MAX_QUERY_COMPLEXITY);
    }
}
