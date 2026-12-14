package org.connecthub.common.exception;

import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.HttpResponseException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maps HTTP and validation failures to a common Problem Details response. */
public final class GlobalExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public void register(JavalinConfig config) {
        config.routes.exception(ServiceFailure.class, (ex, ctx) -> {
            int status = switch (ex.reason()) {
                case INVALID_INPUT -> 400;
                case FORBIDDEN -> 403;
                case NOT_FOUND -> 404;
                case CONFLICT -> 409;
            };
            write(ctx, problem(status, ex.getMessage()));
        });
        config.routes.exception(ConstraintViolationException.class, (ex, ctx) -> {
            var errors = ex.getConstraintViolations().stream()
                    .map(v -> new FieldValidationError(v.getPropertyPath().toString(), v.getMessage()))
                    .sorted(Comparator.comparing(FieldValidationError::field).thenComparing(FieldValidationError::message))
                    .toList();
            write(ctx, validationProblem(errors));
        });
        config.routes.exception(io.javalin.validation.ValidationException.class, (ex, ctx) ->
                write(ctx, problem(400, "Request validation failed")));
        config.routes.exception(HttpResponseException.class, (ex, ctx) -> {
            int status = ex.getStatus();
            write(ctx, problem(status, status < 500 && ex.getMessage() != null && !ex.getMessage().isBlank()
                    ? ex.getMessage() : title(status)));
        });
        config.routes.exception(Exception.class, (ex, ctx) -> {
            if (databaseTimeout(ex)) {
                LOG.warn("Database operation timed out");
                write(ctx, problem(503, "Database temporarily unavailable"));
                return;
            }
            // Keep the stack trace in server logs; never send exception details in a 500 response.
            LOG.error("Unhandled request failure", ex);
            write(ctx, problem(500, "Internal Server Error"));
        });
    }

    private static boolean databaseTimeout(Throwable failure) {
        // PostgreSQL query cancellation and lock timeout, including Hibernate wrappers.
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.sql.SQLException sql &&
                    ("57014".equals(sql.getSQLState()) || "55P03".equals(sql.getSQLState()))) return true;
            if (cause.getCause() == cause) break;
        }
        return false;
    }

    public static Map<String, Object> validationProblem(List<FieldValidationError> errors) {
        var problem = problem(400, "Request validation failed");
        problem.put("errors", List.copyOf(errors));
        return problem;
    }

    public static Map<String, Object> problem(int status, String detail) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", "about:blank");
        result.put("title", title(status));
        result.put("status", status);
        result.put("detail", detail);
        return result;
    }

    private static String title(int status) {
        return switch (status) {
            case 400 -> "Bad Request";
            case 401 -> "Unauthorized";
            case 403 -> "Forbidden";
            case 404 -> "Not Found";
            case 405 -> "Method Not Allowed";
            case 409 -> "Conflict";
            case 413 -> "Content Too Large";
            case 415 -> "Unsupported Media Type";
            case 422 -> "Unprocessable Content";
            case 429 -> "Too Many Requests";
            case 503 -> "Service Unavailable";
            default -> status >= 500 ? "Internal Server Error" : "Request failed";
        };
    }

    private static void write(Context ctx, Map<String, Object> problem) {
        ctx.status((Integer) problem.get("status")).json(problem).contentType("application/problem+json");
    }

    public record FieldValidationError(String field, String message) { }
}
