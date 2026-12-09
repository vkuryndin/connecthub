package org.connecthub;

import org.connecthub.config.BuildInfo;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises the packaged application over the same Nginx entry point used by the team. */
@EnabledIfEnvironmentVariable(named = "TEST_API_URL", matches = ".+")
class ComposeSmokeTest {
    private final HttpClient client = HttpClient.newHttpClient();

    private String get(String path) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(System.getenv("TEST_API_URL") + path))
                .timeout(Duration.ofSeconds(15)).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), path);
        return response.body();
    }

    @Test
    void exposesTheBuiltServiceAndBothApiDescriptions() throws Exception {
        assertTrue(get("/").contains("<title>ConnectHub</title>"));
        assertTrue(get("/swagger-ui/index.html").contains("SwaggerUIBundle"));
        assertEquals("UP", new JSONObject(get("/actuator/health/readiness")).getString("status"));
        var live = new JSONObject(get("/v3/api-docs"));
        assertEquals(BuildInfo.load().version(), live.getJSONObject("info").getString("version"));
        assertTrue(get("/v3/api-docs/contract.yaml").contains("/api/users:"));
    }
}
