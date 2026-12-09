package org.connecthub;

import io.javalin.Javalin;
import io.javalin.json.JavalinJackson3;
import org.connecthub.common.EnvironmentHealthIndicator;
import org.connecthub.common.exception.GlobalExceptionHandler;
import org.connecthub.config.ApplicationConfig;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.BuildInfo;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.config.ModuleConfig;
import org.connecthub.config.OpenApiConfig;
import org.connecthub.config.RequestValidator;

import java.util.List;
import java.util.Map;

public final class ConnectHubApplication implements AutoCloseable {
    private final DatabaseConfig database;
    private final Javalin server;
    private final RequestValidator validator;

    private ConnectHubApplication(DatabaseConfig database, Javalin server, RequestValidator validator) {
        this.database = database;
        this.server = server;
        this.validator = validator;
    }

    public static void main(String[] args) {
        // The server remains open until the JVM shutdown hook closes it.
        //noinspection resource
        ConnectHubApplication app = start(ApplicationConfig.fromEnvironment());
        Runtime.getRuntime().addShutdownHook(new Thread(app::close, "connecthub-shutdown"));
    }

    public static ConnectHubApplication start(ApplicationConfig settings) {
        // Register user, referral and friendship modules here as they are implemented.
        return start(settings, List.of());
    }

    public static ConnectHubApplication start(ApplicationConfig settings, List<ApplicationModule> modules) {
        BuildInfo build = BuildInfo.load();
        ModuleConfig moduleConfig = new ModuleConfig(modules);
        DatabaseConfig database = new DatabaseConfig(settings, moduleConfig.entities());
        Javalin server = null;
        RequestValidator validator = null;
        try {
            validator = new RequestValidator();
            RequestValidator requestValidator = validator;
            var indicator = new EnvironmentHealthIndicator(database.dataSource(), "connecthub", settings.environment(), build.version());
            server = Javalin.create(config -> {
                config.jsonMapper(new JavalinJackson3());
                new GlobalExceptionHandler().register(config);
                OpenApiConfig.register(config, build, moduleConfig.openApiPaths());
                config.routes.get("/actuator/health", ctx -> {
                    boolean up = indicator.databaseUp();
                    ctx.status(up ? 200 : 503).json(Map.of("status", up ? "UP" : "DOWN"));
                });
                config.routes.get("/actuator/health/liveness", ctx -> ctx.json(Map.of("status", "UP")));
                config.routes.get("/actuator/health/readiness", ctx -> {
                    boolean up = indicator.databaseUp();
                    ctx.status(up ? 200 : 503).json(Map.of("status", up ? "UP" : "DOWN"));
                });
                config.routes.get("/actuator/health/environment", ctx -> {
                    var health = indicator.health();
                    ctx.status("UP".equals(health.status()) ? 200 : 503).json(Map.of(
                            "status", health.status(), "components", Map.of("runtimeInfo", health)));
                });
                config.routes.get("/actuator/info", ctx -> ctx.json(Map.of("build", Map.of(
                        "name", "connecthub", "artifact", "connecthub", "group", "org.connecthub", "version", build.version()))));
                moduleConfig.registerRoutes(config, database.transactions(), requestValidator);
            });
            server.start(settings.port());
            return new ConnectHubApplication(database, server, validator);
        } catch (RuntimeException | Error ex) {
            try { if (server != null) server.stop(); }
            finally {
                try { if (validator != null) validator.close(); }
                finally { database.close(); }
            }
            throw ex;
        }
    }

    public int port() { return server.port(); }
    public DatabaseConfig database() { return database; }
    public RequestValidator validator() { return validator; }

    @Override
    public void close() {
        try { server.stop(); }
        finally {
            try { validator.close(); }
            finally { database.close(); }
        }
    }
}
