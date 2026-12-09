package org.connecthub.config;

import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.json.JavalinJackson3;
import org.connecthub.common.TransactionManager;
import org.connecthub.common.exception.GlobalExceptionHandler;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ModuleConfigTest {
    private static ApplicationModule module(List<Class<?>> entities, Map<String, Map<String, Object>> paths) {
        return new ApplicationModule() {
            public List<Class<?>> entities() { return entities; }
            public Map<String, Map<String, Object>> openApiPaths() { return paths; }
            public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) { }
        };
    }

    private static Map<String, Object> operation(String description) {
        return Map.of("responses", Map.of("200", Map.of("description", description)));
    }

    @Test
    void emptyModulesPreserveExistingInfrastructure() {
        var config = new ModuleConfig(List.of());
        assertTrue(config.entities().isEmpty());
        assertTrue(config.openApiPaths().isEmpty());
    }

    @Test
    void collectsDistinctEntityClassesAndCopiesModuleList() {
        List<ApplicationModule> modules = new ArrayList<>(List.of(
                module(List.of(String.class, Integer.class), Map.of()),
                module(List.of(Integer.class, Long.class), Map.of())));
        var config = new ModuleConfig(modules);
        modules.clear();
        assertEquals(List.of(String.class, Integer.class, Long.class), config.entities());
        // Verify that callers cannot modify the registered entity list.
        var entities = config.entities();
        assertThrows(UnsupportedOperationException.class, entities::clear);
    }

    @Test
    void mergesDifferentMethodsForSamePathAndDifferentPaths() {
        var get = operation("Read");
        var post = operation("Create");
        var config = new ModuleConfig(List.of(
                module(List.of(), Map.of("/api/example", Map.of("get", get))),
                module(List.of(), Map.of("/api/example", Map.of("post", post),
                        "/api/other", Map.of("get", get)))));
        assertEquals(Map.of("get", get, "post", post), config.openApiPaths().get("/api/example"));
        assertEquals(Map.of("get", get), config.openApiPaths().get("/api/other"));
    }

    @Test
    void rejectsPathOutsideApiNamespace() {
        assertThrows(IllegalArgumentException.class, () -> new ModuleConfig(List.of(
                module(List.of(), Map.of("/actuator/health", Map.of("get", operation("Read")))))));
    }

    @Test
    void rejectsUppercaseHttpMethod() {
        assertThrows(IllegalArgumentException.class, () -> new ModuleConfig(List.of(
                module(List.of(), Map.of("/api/example", Map.of("GET", operation("Read")))))));
    }

    @Test
    void rejectsNonObjectOperation() {
        assertThrows(IllegalArgumentException.class, () -> new ModuleConfig(List.of(
                module(List.of(), Map.of("/api/example", Map.of("get", "invalid"))))));
    }

    @Test
    void rejectsDuplicateOpenApiOperation() {
        var paths = Map.of("/api/example", Map.<String, Object>of("get", operation("Read")));
        var failure = assertThrows(IllegalArgumentException.class, () -> new ModuleConfig(List.of(
                module(List.of(), paths), module(List.of(), paths))));
        assertTrue(failure.getMessage().contains("get /api/example"));
    }

    @Test
    void registersModuleRouteAndPublishesSameDescriptionInJsonAndYaml() throws Exception {
        var build = BuildInfo.load();
        var transactions = mock(TransactionManager.class);
        try (var validator = new RequestValidator()) {
            var module = new ApplicationModule() {
                public List<Class<?>> entities() { return List.of(); }
                public Map<String, Map<String, Object>> openApiPaths() {
                    return Map.of("/api/example", Map.of("get", operation("Проверка")));
                }
                public void registerRoutes(JavalinConfig config, TransactionManager tx, RequestValidator validation) {
                    assertSame(transactions, tx);
                    assertSame(validator, validation);
                    config.routes.get("/api/example", ctx -> ctx.json(Map.of("result", "ok")));
                }
            };
            var modules = new ModuleConfig(List.of(module));
            var server = Javalin.create(config -> {
                config.jsonMapper(new JavalinJackson3());
                new GlobalExceptionHandler().register(config);
                OpenApiConfig.register(config, build, modules.openApiPaths());
                modules.registerRoutes(config, transactions, validator);
            });
            try {
                server.start(0);
                assertEquals("ok", new JSONObject(get(server, "/api/example")).getString("result"));
                var json = new JSONObject(get(server, "/v3/api-docs"));
                assertEquals("Проверка", json.getJSONObject("paths").getJSONObject("/api/example")
                        .getJSONObject("get").getJSONObject("responses").getJSONObject("200").getString("description"));
                Map<?, ?> yaml = new YAMLMapper().readValue(get(server, "/v3/api-docs.yaml"), Map.class);
                assertEquals(OpenApiConfig.specification(build, modules.openApiPaths()), yaml);
            } finally { server.stop(); }
        }
    }

    private static String get(Javalin server, String path) throws Exception {
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + server.port() + path)).timeout(Duration.ofSeconds(10)).GET().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, response.statusCode(), path);
        return response.body();
    }
}
