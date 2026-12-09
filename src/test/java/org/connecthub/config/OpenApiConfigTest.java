package org.connecthub.config;

import io.javalin.Javalin;
import io.javalin.json.JavalinJackson3;
import org.connecthub.common.exception.GlobalExceptionHandler;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiConfigTest {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(5)).build();
    private static Javalin server;
    private static BuildInfo build;

    @BeforeAll
    static void start() {
        build = BuildInfo.load();
        server = Javalin.create(config -> {
            config.jsonMapper(new JavalinJackson3());
            new GlobalExceptionHandler().register(config);
            OpenApiConfig.register(config, build);
        });
        server.start(0);
    }

    @AfterAll
    static void stop() { if (server != null) server.stop(); }

    private HttpResponse<byte[]> get(String path) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private String body(HttpResponse<byte[]> response) {
        return new String(response.body(), StandardCharsets.UTF_8);
    }

    @Test
    void providesOpenApiJsonWithCurrentBuildVersion() throws Exception {
        var response = get("/v3/api-docs");
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        var spec = new JSONObject(body(response));
        assertEquals("3.1.0", spec.getString("openapi"));
        assertEquals("ConnectHub API", spec.getJSONObject("info").getString("title"));
        assertEquals(build.version(), spec.getJSONObject("info").getString("version"));
        assertNotNull(spec.getJSONObject("paths"));
    }

    @Test
    void yamlAndJsonDescribeTheSameApi() throws Exception {
        var response = get("/v3/api-docs.yaml");
        assertEquals(200, response.statusCode());
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.matches("(?i)application/yaml\\s*;\\s*charset\\s*=\\s*(utf-8|\"utf-8\")\\s*"), contentType);
        Map<?, ?> yaml = new YAMLMapper().readValue(body(response), Map.class);
        assertEquals(new JSONObject(body(get("/v3/api-docs"))).toMap(), yaml);
        assertEquals(OpenApiConfig.specification(build), yaml);
    }

    @Test
    void exposesTargetContractSeparatelyFromImplementedRoutes() throws Exception {
        var response = get("/v3/api-docs/contract.yaml");
        assertEquals(200, response.statusCode());
        var contract = new JSONObject(new YAMLMapper().readValue(body(response), Map.class));
        assertEquals(11, contract.getJSONObject("paths").length());
        var errors = contract.getJSONObject("paths").getJSONObject("/api/users")
                .getJSONObject("post").getJSONObject("responses").getJSONObject("409").getJSONObject("content");
        assertTrue(errors.has("application/problem+json"));
        var live = new JSONObject(body(get("/v3/api-docs")));
        assertFalse(live.getJSONObject("paths").has("/api/users"));
        assertTrue(live.getJSONObject("components").getJSONObject("schemas").has("Error"));
    }

    @Test
    void returnsSwaggerConfiguration() throws Exception {
        var response = get("/v3/api-docs/swagger-config");
        assertEquals(200, response.statusCode());
        assertEquals("/v3/api-docs", new JSONObject(body(response)).getString("url"));
    }

    @Test
    void redirectsLegacySwaggerAddress() throws Exception {
        var response = get("/swagger-ui.html");
        assertTrue(response.statusCode() >= 300 && response.statusCode() < 400);
        assertEquals("/swagger-ui/index.html", URI.create(response.headers().firstValue("Location").orElseThrow()).getPath());
    }

    @Test
    void servesSwaggerPageWithoutAuthentication() throws Exception {
        var response = get("/swagger-ui/index.html");
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("text/html"));
        String html = body(response);
        assertTrue(html.contains("SwaggerUIBundle"));
        assertTrue(html.contains("/v3/api-docs"));
        assertTrue(html.contains("validatorUrl: null"));
        for (String asset : new String[]{"swagger-ui.css", "swagger-ui-bundle.js", "swagger-ui-standalone-preset.js", "favicon-32x32.png"}) {
            assertTrue(html.contains("/swagger-ui/" + asset), asset);
        }
    }

    @ParameterizedTest
    @CsvSource({"swagger-ui.css,text/css", "swagger-ui-bundle.js,application/javascript",
            "swagger-ui-standalone-preset.js,application/javascript", "favicon-32x32.png,image/png"})
    void servesNonEmptyLocalSwaggerAssets(String asset, String contentType) throws Exception {
        var response = get("/swagger-ui/" + asset);
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith(contentType));
        assertTrue(response.body().length > 0);
        if (asset.endsWith(".png")) {
            assertArrayEquals(new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47}, java.util.Arrays.copyOf(response.body(), 4));
        }
    }
}
