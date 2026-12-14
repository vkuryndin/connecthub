package org.connecthub.config;

import io.javalin.Javalin;
import jakarta.validation.constraints.NotBlank;
import org.connecthub.common.exception.GlobalExceptionHandler;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class RequestBodyHttpTest {
    public record Input(@NotBlank(message = "Name is required") String name) { }
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static Javalin server;
    private static RequestValidator validator;

    @BeforeAll
    static void start() {
        validator = new RequestValidator();
        server = Javalin.create(config -> {
            config.http.maxRequestSize = RequestValidator.MAX_BODY_BYTES;
            config.jsonMapper(RequestValidator.apiJsonMapper());
            new GlobalExceptionHandler().register(config);
            config.routes.post("/test", ctx -> ctx.json(validator.readBody(ctx, Input.class)));
            config.routes.get("/test/{id}", ctx -> ctx.json(ctx.pathParamAsClass("id", Integer.class).get()));
        });
        server.start(0);
    }

    @AfterAll
    static void stop() {
        try { if (server != null) server.stop(); }
        finally { if (validator != null) validator.close(); }
    }

    @Test
    void returnsValidatedJsonIncludingUnicode() throws Exception {
        var response = post("{\"name\":\"Анна\"}", "application/json; charset=UTF-8");
        assertEquals(200, response.statusCode());
        assertEquals("Анна", new JSONObject(response.body()).getString("name"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", "{\"name\":[\"secret-value\"]}", "", "  ", "null"})
    void rejectsMalformedOrMissingJsonWithoutLeakingInput(String body) throws Exception {
        var response = post(body, "application/json");
        var problem = assertProblem(response, 400);
        assertFalse(problem.toString().contains("secret-value"));
        assertFalse(problem.toString().contains("JacksonException"));
    }

    @Test
    void returnsBeanValidationDetailsForInvalidDto() throws Exception {
        var problem = assertProblem(post("{\"name\":\" \"}", "application/json"), 400);
        assertEquals("name", problem.getJSONArray("errors").getJSONObject(0).getString("field"));
        assertEquals("Name is required", problem.getJSONArray("errors").getJSONObject(0).getString("message"));
    }

    @Test
    void rejectsNonJsonMediaType() throws Exception {
        assertProblem(post("{\"name\":\"Alice\"}", "text/plain"), 415);
    }

    @Test
    void returnsProblemJsonForInvalidPathParameter() throws Exception {
        var response = HTTP.send(HttpRequest.newBuilder(uri("/test/not-a-number"))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertProblem(response, 400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\":\"first\",\"name\":\"second\"}", "{\"name\":\"first\"} {}"})
    void rejectsAmbiguousJson(String body) throws Exception {
        assertProblem(post(body, "application/json"), 400);
    }

    @Test
    void rejectsOversizedBody() throws Exception {
        assertEquals(413, post("{\"name\":\"" + "x".repeat(17000) + "\"}", "application/json").statusCode());
    }

    private static URI uri(String path) { return URI.create("http://127.0.0.1:" + server.port() + path); }

    private static HttpResponse<String> post(String body, String contentType) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(uri("/test")).timeout(Duration.ofSeconds(10))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static JSONObject assertProblem(HttpResponse<String> response, int status) {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json"));
        var problem = new JSONObject(response.body());
        assertEquals(status, problem.getInt("status"));
        assertFalse(problem.getString("detail").isBlank());
        return problem;
    }
}
