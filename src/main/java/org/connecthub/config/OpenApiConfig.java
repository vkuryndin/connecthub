package org.connecthub.config;

import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.NotFoundResponse;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class OpenApiConfig {
    private static final byte[] CONTRACT = readContract();
    private static final Map<String, Object> CONTRACT_DOCUMENT =
            new YAMLMapper().readValue(CONTRACT, new TypeReference<>() {});

    private static byte[] readContract() {
        try (var stream = OpenApiConfig.class.getResourceAsStream("/api/openapi.yaml")) {
            return Objects.requireNonNull(stream, "Missing API contract").readAllBytes();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private OpenApiConfig() { }

    public static Map<String, Object> specification(BuildInfo build) {
        return specification(build, Map.of());
    }

    public static Map<String, Object> specification(BuildInfo build, Map<String, Map<String, Object>> paths) {
        return Map.of("openapi", CONTRACT_DOCUMENT.get("openapi"), "info", Map.of(
                "title", "ConnectHub API", "version", build.version(),
                "description", "Сервис друзей и реферальных приглашений"), "paths", Map.copyOf(paths),
                "components", CONTRACT_DOCUMENT.get("components"),
                "security", CONTRACT_DOCUMENT.get("security"));
    }

    public static void register(JavalinConfig config, BuildInfo build) {
        register(config, build, Map.of());
    }

    public static void register(JavalinConfig config, BuildInfo build, Map<String, Map<String, Object>> paths) {
        // Both formats use the same startup snapshot of the module contract.
        var specification = specification(build, paths);
        byte[] json = new JsonMapper().writeValueAsBytes(specification);
        byte[] yaml = new YAMLMapper().writeValueAsString(specification).getBytes(StandardCharsets.UTF_8);
        config.routes.get("/v3/api-docs", ctx -> ctx.contentType("application/json").result(json));
        config.routes.get("/v3/api-docs.yaml", ctx -> ctx.contentType("application/yaml; charset=UTF-8")
                .result(yaml));
        config.routes.get("/v3/api-docs/contract.yaml", ctx -> ctx.contentType("application/yaml; charset=UTF-8").result(CONTRACT));
        config.routes.get("/v3/api-docs/swagger-config", ctx -> ctx.json(Map.of("url", "/v3/api-docs")));
        config.routes.get("/swagger-ui.html", ctx -> ctx.redirect("/swagger-ui/index.html"));
        config.routes.get("/swagger-ui/index.html", ctx -> ctx.html("""
                <!doctype html>
                <html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
                <title>ConnectHub API</title><link rel="stylesheet" href="/swagger-ui/swagger-ui.css">
                <link rel="icon" href="/swagger-ui/favicon-32x32.png"></head>
                <body><div id="swagger-ui"></div>
                <script src="/swagger-ui/swagger-ui-bundle.js"></script>
                <script src="/swagger-ui/swagger-ui-standalone-preset.js"></script>
                <script>window.onload = function () { SwaggerUIBundle({urls: [{name: 'Реализованные маршруты', url: '/v3/api-docs'}, {name: 'Контракт команды', url: '/v3/api-docs/contract.yaml'}], validatorUrl: null, dom_id: '#swagger-ui', presets: [SwaggerUIBundle.presets.apis, SwaggerUIStandalonePreset], layout: 'StandaloneLayout'}); };</script>
                </body></html>
                """));
        asset(config, build, "swagger-ui.css", "text/css");
        asset(config, build, "swagger-ui-bundle.js", "application/javascript");
        asset(config, build, "swagger-ui-standalone-preset.js", "application/javascript");
        asset(config, build, "favicon-32x32.png", "image/png");
    }

    private static void asset(JavalinConfig config, BuildInfo build, String file, String type) {
        config.routes.get("/swagger-ui/" + file, ctx -> serve(ctx, build, file, type));
    }

    private static void serve(Context ctx, BuildInfo build, String file, String type) throws IOException {
        String path = "/META-INF/resources/webjars/swagger-ui/" + build.swaggerVersion() + "/" + file;
        try (var stream = OpenApiConfig.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new NotFoundResponse();
            }
            ctx.contentType(type).result(stream.readAllBytes());
        }
    }
}
