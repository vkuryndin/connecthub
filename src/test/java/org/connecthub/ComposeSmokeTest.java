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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
        for (String asset : List.of("/swagger-ui/swagger-ui-bundle.js", "/swagger-ui/swagger-ui.css", "/favicon.svg")) {
            assertFalse(get(asset).isBlank(), asset);
        }
        for (String route : List.of("/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness")) {
            assertEquals("UP", new JSONObject(get(route)).getString("status"), route);
        }
        var live = new JSONObject(get("/v3/api-docs"));
        assertEquals(BuildInfo.load().version(), live.getJSONObject("info").getString("version"));
        assertTrue(get("/v3/api-docs/contract.yaml").contains("/api/users:"));
    }

    @Test
    void reportsTheExpectedBuildAndPostgresBehindNginx() throws Exception {
        var health = new JSONObject(get("/actuator/health/environment"));
        assertEquals("UP", health.getString("status"));
        var details = health.getJSONObject("components").getJSONObject("runtimeInfo").getJSONObject("details");
        assertEquals("connecthub", details.getString("application"));
        String version = BuildInfo.load().version();
        assertEquals(version, details.getString("version"));
        assertEquals(version, new JSONObject(get("/actuator/info")).getJSONObject("build").getString("version"));
        var runtime = details.getJSONObject("runtime");
        assertEquals(System.getenv("EXPECTED_APP_ENV"), runtime.getString("environment"));
        assertFalse(runtime.getString("hostname").isBlank());
        assertFalse(runtime.getJSONArray("ipAddresses").isEmpty());
        var db = details.getJSONObject("database");
        assertEquals("connecthub", db.getString("name"));
        assertTrue(db.getString("version").startsWith("19."));
        assertFalse(db.getString("server_address").isBlank());
        assertEquals(5432, db.getInt("server_port"));
    }
}
