package com.nkomalwar.jobsearch.tracker.config;

import graphql.language.StringValue;
import graphql.schema.Coercing;
import graphql.schema.CoercingParseLiteralException;
import graphql.schema.CoercingParseValueException;
import graphql.schema.CoercingSerializeException;
import graphql.schema.GraphQLScalarType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;

import java.time.Instant;
import java.time.format.DateTimeParseException;

/**
 * Registers the custom {@code Instant} scalar declared in {@code schema.graphqls}. Serialized
 * as an ISO-8601 string so the React SPA can hand values straight to {@code new Date(...)}.
 * Kept as a hand-rolled coercing rather than pulling in graphql-java-extended-scalars for one type.
 */
@Configuration
public class GraphQlConfig {

    @Bean
    public RuntimeWiringConfigurer instantScalarConfigurer() {
        return wiring -> wiring.scalar(instantScalar());
    }

    private GraphQLScalarType instantScalar() {
        return GraphQLScalarType.newScalar()
                .name("Instant")
                .description("An instant in time, ISO-8601 UTC (e.g. 2026-07-24T10:15:30Z)")
                .coercing(new Coercing<Instant, String>() {
                    @Override
                    public String serialize(Object input) {
                        if (input instanceof Instant instant) {
                            return instant.toString();
                        }
                        throw new CoercingSerializeException("Expected an Instant, got " + input);
                    }

                    @Override
                    public Instant parseValue(Object input) {
                        try {
                            return Instant.parse(input.toString());
                        } catch (DateTimeParseException e) {
                            throw new CoercingParseValueException("Invalid Instant: " + input, e);
                        }
                    }

                    @Override
                    public Instant parseLiteral(Object input) {
                        if (input instanceof StringValue sv) {
                            try {
                                return Instant.parse(sv.getValue());
                            } catch (DateTimeParseException e) {
                                throw new CoercingParseLiteralException("Invalid Instant: " + sv.getValue(), e);
                            }
                        }
                        throw new CoercingParseLiteralException("Expected a String literal for Instant");
                    }
                })
                .build();
    }
}
