package org.connecthub.config;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

/** Explicit Jakarta Bean Validation without a dependency on a server framework. */
public final class RequestValidator implements AutoCloseable {
    private final ValidatorFactory factory = Validation.byDefaultProvider().configure()
            .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory();

    public <T> T validate(T value) {
        var violations = factory.getValidator().validate(value);
        if (!violations.isEmpty()) throw new ConstraintViolationException(violations);
        return value;
    }

    @Override
    public void close() { factory.close(); }
}
