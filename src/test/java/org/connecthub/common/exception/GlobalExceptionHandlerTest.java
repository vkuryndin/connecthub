package org.connecthub.common.exception;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.validation.FieldError;
import org.springframework.validation.MapBindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;

import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void returnsBadRequestProblemDetailForValidationFailure() throws Exception {
        ResponseEntity<Object> response = handleValidationErrors(
                new FieldError("request", "email", "Invalid email address"));

        ProblemDetail problem = problemDetail(response);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(400, problem.getStatus());
        assertNull(problem.getType());
        assertEquals("Bad Request", problem.getTitle());
        assertEquals("Request validation failed", problem.getDetail());
    }

    @Test
    void includesFieldNameAndValidationMessage() throws Exception {
        ProblemDetail problem = problemDetail(handleValidationErrors(
                new FieldError("request", "email", "Invalid email address")));

        assertEquals(List.of(
                new GlobalExceptionHandler.FieldValidationError(
                        "email", "Invalid email address")),
                validationErrors(problem));
    }

    @Test
    void includesErrorsForAllInvalidFields() throws Exception {
        ProblemDetail problem = problemDetail(handleValidationErrors(
                new FieldError("request", "email", "Invalid email address"),
                new FieldError("request", "name", "Must not be blank")));

        assertEquals(List.of(
                new GlobalExceptionHandler.FieldValidationError(
                        "email", "Invalid email address"),
                new GlobalExceptionHandler.FieldValidationError(
                        "name", "Must not be blank")),
                validationErrors(problem));
    }

    @Test
    void preservesMultipleValidationMessagesForTheSameField() throws Exception {
        ProblemDetail problem = problemDetail(handleValidationErrors(
                new FieldError("request", "name", "Must not be blank"),
                new FieldError("request", "name", "Must be at least 3 characters")));

        assertEquals(List.of(
                new GlobalExceptionHandler.FieldValidationError(
                        "name", "Must not be blank"),
                new GlobalExceptionHandler.FieldValidationError(
                        "name", "Must be at least 3 characters")),
                validationErrors(problem));
    }

    @Test
    void doesNotIncludeRejectedFieldValueInValidationError() throws Exception {
        FieldError error = new FieldError(
                "request", "password", "rejected-value", false,
                null, null, "Password is invalid");

        ProblemDetail problem = problemDetail(handleValidationErrors(error));

        assertEquals(List.of(
                new GlobalExceptionHandler.FieldValidationError(
                        "password", "Password is invalid")),
                validationErrors(problem));
    }

    private ResponseEntity<Object> handleValidationErrors(FieldError... errors)
            throws Exception {
        MapBindingResult bindingResult = new MapBindingResult(
                new HashMap<>(), "request");
        for (FieldError error : errors) {
            bindingResult.addError(error);
        }

        MethodArgumentNotValidException exception =
                new MethodArgumentNotValidException(
                        mock(MethodParameter.class), bindingResult);

        ServletWebRequest request = new ServletWebRequest(
                new MockHttpServletRequest(), new MockHttpServletResponse());

        return handler.handleException(exception, request);
    }

    private static ProblemDetail problemDetail(ResponseEntity<Object> response) {
        assertNotNull(response);
        return assertInstanceOf(ProblemDetail.class, response.getBody());
    }

    private static Object validationErrors(ProblemDetail problem) {
        assertNotNull(problem.getProperties());
        return problem.getProperties().get("errors");
    }
}
