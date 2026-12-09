package org.connecthub.config;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class RequestValidatorTest {
    public record Input(@NotBlank(message = "Name is required") String name,
                        @Size(min = 3, max = 8, message = "Length must be between {min} and {max}") String code) { }

    @Test
    void returnsValidInputUnchanged() {
        try (var validator = new RequestValidator()) {
            var input = new Input("Alice", "ABC123");
            assertSame(input, validator.validate(input));
        }
    }

    @Test
    void reportsAllInvalidFields() {
        try (var validator = new RequestValidator()) {
            var error = assertThrows(ConstraintViolationException.class,
                    () -> validator.validate(new Input(" ", "A")));
            assertEquals(Set.of("name", "code"), error.getConstraintViolations().stream()
                    .map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet()));
            assertEquals(Set.of("Name is required", "Length must be between 3 and 8"),
                    error.getConstraintViolations().stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet()));
        }
    }

    @Test
    void rejectsNullInput() {
        try (var validator = new RequestValidator()) {
            assertThrows(IllegalArgumentException.class, () -> validator.validate(null));
        }
    }
}
