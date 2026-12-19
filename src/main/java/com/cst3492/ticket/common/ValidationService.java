package com.cst3492.ticket.common;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.ws.rs.core.Response;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Runs Jakarta Bean Validation and translates the result into the API error
 * format. Programmatic validation keeps the JSON response deterministic while
 * still using the validation annotations on request DTOs.
 */
@ApplicationScoped
public class ValidationService {

    private ValidatorFactory factory;
    private Validator validator;

    @PostConstruct
    void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @PreDestroy
    void close() {
        if (factory != null) {
            factory.close();
        }
    }

    public <T> void validate(T target) {
        if (target == null) {
            throw new ApiException(Response.Status.BAD_REQUEST,
                    "VALIDATION_FAILED", "Request body is required.");
        }

        Set<ConstraintViolation<T>> violations = validator.validate(target);
        if (violations.isEmpty()) {
            return;
        }

        Map<String, String> fieldErrors = new TreeMap<>();
        for (ConstraintViolation<T> violation : violations) {
            String field = violation.getPropertyPath().toString();
            fieldErrors.merge(field, violation.getMessage(), (first, second) -> first + "; " + second);
        }

        throw new ApiException(Response.Status.BAD_REQUEST,
                "VALIDATION_FAILED", "Request validation failed.", fieldErrors);
    }
}
