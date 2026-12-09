package org.connecthub.config;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Collects entity mappings and OpenAPI descriptions before application startup. */
public final class ModuleConfig {
    private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "patch",
            "delete", "head", "options", "trace");

    private final List<ApplicationModule> modules;
    private final List<Class<?>> entities;
    private final Map<String, Map<String, Object>> paths;

    public ModuleConfig(List<ApplicationModule> modules) {
        this.modules = List.copyOf(modules);
        entities = this.modules.stream().flatMap(module -> module.entities().stream()).distinct().toList();
        Map<String, Map<String, Object>> collected = new LinkedHashMap<>();
        for (var module : this.modules) {
            module.openApiPaths().forEach((path, methods) -> {
                if (!path.startsWith("/api/")) {
                    throw new IllegalArgumentException("Module path must start with /api/: " + path);
                }
                var target = collected.computeIfAbsent(path, key -> new LinkedHashMap<>());
                methods.forEach((method, operation) -> {
                    if (!HTTP_METHODS.contains(method) || !(operation instanceof Map<?, ?>)) {
                        throw new IllegalArgumentException("Invalid OpenAPI operation: " + method + " " + path);
                    }
                    // Fail at startup instead of silently overwriting another module's contract.
                    if (target.putIfAbsent(method, operation) != null) {
                        throw new IllegalArgumentException("Duplicate OpenAPI operation: " + method + " " + path);
                    }
                });
            });
        }
        collected.replaceAll((path, methods) -> Map.copyOf(methods));
        paths = Map.copyOf(collected);
    }

    public List<Class<?>> entities() {
        return entities;
    }

    public Map<String, Map<String, Object>> openApiPaths() {
        return paths;
    }

    public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
        for (var module : modules) {
            module.registerRoutes(config, transactions, validator);
        }
    }
}
