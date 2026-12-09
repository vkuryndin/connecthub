package org.connecthub.common.exception;

import org.junit.jupiter.api.Test;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson3;
import jakarta.validation.constraints.Pattern;
import org.connecthub.config.RequestValidator;
import org.json.JSONObject;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.time.Duration;

import static org.connecthub.common.exception.GlobalExceptionHandler.*;
import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {
    @Test
    void returnsBadRequestProblemDetailForValidationFailure() throws Exception {
        try (var validator = new RequestValidator()) {
            var server = Javalin.create(config -> {
                config.jsonMapper(new JavalinJackson3());
                new GlobalExceptionHandler().register(config);
                config.routes.get("/test", ctx -> validator.validate(new EmailInput("rejected-value")));
            });
            try {
                server.start(0);
                var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + "/test"))
                        .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
                assertEquals(400, response.statusCode());
                assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json"));
                var problem = new JSONObject(response.body());
                assertEquals(400, problem.getInt("status"));
                assertEquals("Bad Request", problem.getString("title"));
                assertEquals("Request validation failed", problem.getString("detail"));
                assertEquals("email", problem.getJSONArray("errors").getJSONObject(0).getString("field"));
                assertEquals("Invalid email address", problem.getJSONArray("errors").getJSONObject(0).getString("message"));
                assertFalse(response.body().contains("rejected-value"));
            } finally { server.stop(); }
        }
    }
    public record EmailInput(@Pattern(regexp = "[^@]+@[^@]+", message = "Invalid email address") String email) { }
    @Test
    void includesFieldNameAndValidationMessage() {
        var errors = List.of(new FieldValidationError("email", "Invalid email address"));
        assertEquals(errors, validationProblem(errors).get("errors"));
    }
    @Test
    void includesErrorsForAllInvalidFields() {
        var errors = List.of(new FieldValidationError("email", "Invalid email address"), new FieldValidationError("name", "Must not be blank"));
        assertEquals(errors, validationProblem(errors).get("errors"));
    }
    @Test
    void preservesMultipleValidationMessagesForTheSameField() {
        var errors = List.of(new FieldValidationError("name", "Must not be blank"), new FieldValidationError("name", "Must be at least 3 characters"));
        assertEquals(errors, validationProblem(errors).get("errors"));
    }
    @Test
    void doesNotIncludeRejectedFieldValueInValidationError() {
        var problem = validationProblem(List.of(new FieldValidationError("password", "Password is invalid")));
        assertFalse(problem.toString().contains("rejected-value"));
        assertEquals(List.of(new FieldValidationError("password", "Password is invalid")), problem.get("errors"));
    }
}
