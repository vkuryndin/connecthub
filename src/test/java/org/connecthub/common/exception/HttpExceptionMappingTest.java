package org.connecthub.common.exception;

import io.javalin.Javalin;
import io.javalin.http.NotFoundResponse;
import io.javalin.json.JavalinJackson3;
import org.connecthub.contract.ServiceFailure;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class HttpExceptionMappingTest {
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static Javalin server;

    @BeforeAll
    static void start() {
        server = Javalin.create(config -> {
            config.http.prefer405over404 = true;
            config.jsonMapper(new JavalinJackson3());
            new GlobalExceptionHandler().register(config);
            config.routes.post("/write-only", ctx -> ctx.status(204));
            config.routes.get("/domain/{reason}", ctx -> {
                throw new ServiceFailure(ServiceFailure.Reason.valueOf(ctx.pathParam("reason")), "Public detail");
            });
            config.routes.get("/missing", ctx -> { throw new NotFoundResponse(); });
            config.routes.get("/failure", ctx -> { throw new IllegalStateException("private diagnostic details"); });
        });
        server.start(0);
    }

    @AfterAll
    static void stop() { if (server != null) server.stop(); }

    private JSONObject getProblem(String path, int status) throws Exception {
        var response = HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json"));
        var problem = new JSONObject(response.body());
        assertEquals(status, problem.getInt("status"));
        assertEquals("about:blank", problem.getString("type"));
        return problem;
    }

    @ParameterizedTest
    @CsvSource({"INVALID_INPUT,400", "FORBIDDEN,403", "NOT_FOUND,404", "CONFLICT,409"})
    void mapsDomainFailuresToTheContract(String reason, int status) throws Exception {
        assertEquals("Public detail", getProblem("/domain/" + reason, status).getString("detail"));
    }

    @Test
    void mapsNotFoundExceptionToProblemJson() throws Exception {
        var problem = getProblem("/missing", 404);
        assertEquals("Not Found", problem.getString("title"));
        assertFalse(problem.getString("detail").isBlank());
    }

    @Test
    void mapsUnknownRouteToProblemJson() throws Exception {
        assertEquals("Not Found", getProblem("/unknown-route", 404).getString("title"));
    }

    @Test
    void mapsUnsupportedHttpMethodToProblemJson() throws Exception {
        assertEquals("Method Not Allowed", getProblem("/write-only", 405).getString("title"));
    }

    @Test
    void mapsUnexpectedExceptionWithoutLeakingDetails() throws Exception {
        var problem = getProblem("/failure", 500);
        assertEquals("Internal Server Error", problem.getString("title"));
        assertEquals("Internal Server Error", problem.getString("detail"));
        assertFalse(problem.toString().contains("private diagnostic details"));
        assertFalse(problem.toString().contains("IllegalStateException"));
    }

    @ParameterizedTest
    @CsvSource({"400,Bad Request", "401,Unauthorized", "403,Forbidden", "404,Not Found",
            "405,Method Not Allowed", "409,Conflict", "415,Unsupported Media Type", "503,Service Unavailable",
            "500,Internal Server Error", "422,Unprocessable Content",
            "413,Content Too Large", "429,Too Many Requests"})
    void mapsProblemTitlesForSupportedStatusCodes(int status, String title) {
        var problem = GlobalExceptionHandler.problem(status, "Example detail");
        assertEquals(status, problem.get("status"));
        assertEquals(title, problem.get("title"));
        assertEquals("about:blank", problem.get("type"));
        assertEquals("Example detail", problem.get("detail"));
    }
}
