package org.connecthub.config;

import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import io.javalin.http.UnsupportedMediaTypeResponse;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import tools.jackson.core.JacksonException;

/** Explicit Jakarta Bean Validation without a dependency on a server framework. */
public final class RequestValidator implements AutoCloseable {
    // Parameter interpolation is sufficient for DTO messages and avoids EL expressions in them.
    private final ValidatorFactory factory = Validation.byDefaultProvider().configure()
            .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory();
    private final Validator validator = factory.getValidator();

    public <T> T validate(T value) {
        var violations = validator.validate(value);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
        return value;
    }

    /** Parse and validate an HTTP DTO without exposing JSON parser details. */
    public <T> T readBody(Context context, Class<T> type) {
        String contentType = context.contentType();
        if (contentType == null || !"application/json".equalsIgnoreCase(contentType.split(";", 2)[0].trim())) {
            throw new UnsupportedMediaTypeResponse("Content-Type must be application/json");
        }
        String body = context.body();
        if (body.isBlank() || "null".equals(body.strip())) {
            throw new BadRequestResponse("Request body is required");
        }
        T value;
        try {
            value = context.jsonMapper().fromJsonString(body, type);
        } catch (JacksonException ex) {
            throw new BadRequestResponse("Invalid JSON request body");
        }
        // A JSON mapper can return null despite its declared non-null contract.
        //noinspection ConstantValue
        if (value == null) {
            throw new BadRequestResponse("Request body is required");
        }
        return validate(value);
    }

    @Override
    public void close() {
        factory.close();
    }
}
