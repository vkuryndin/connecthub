package org.connecthub;

import io.javalin.Javalin;
import org.connecthub.common.EnvironmentHealthIndicator;
import org.connecthub.common.exception.GlobalExceptionHandler;
import org.connecthub.common.logging.HttpRequestLogging;
import org.connecthub.config.ApplicationConfig;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.BuildInfo;
import org.connecthub.config.DatabaseConfig;
import org.connecthub.config.ModuleConfig;
import org.connecthub.config.OpenApiConfig;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.config.FriendshipModule;
import org.connecthub.referral.config.ReferralModule;
import org.connecthub.user.config.UserModule;
import org.connecthub.user.config.UserComponents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** Composition root: owns the server and the shared infrastructure resources. */
public final class ConnectHubApplication implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(ConnectHubApplication.class);
    private final DatabaseConfig database;
    private final Javalin server;
    private final RequestValidator validator;
    private final AtomicBoolean closed = new AtomicBoolean();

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
        var users = new UserComponents();
        return start(settings, List.of(new UserModule(users), new ReferralModule(users), new FriendshipModule(users)));
    }

    public static ConnectHubApplication start(ApplicationConfig settings, List<ApplicationModule> modules) {
        BuildInfo build = BuildInfo.load();
        LOG.info("Starting ConnectHub version={} environment={}", build.version(), settings.environment());
        ModuleConfig moduleConfig = new ModuleConfig(modules);
        DatabaseConfig database = new DatabaseConfig(settings, moduleConfig.entities());
        Javalin server = null;
        RequestValidator validator = null;
        try {
            validator = new RequestValidator();
            RequestValidator requestValidator = validator;
            var indicator = new EnvironmentHealthIndicator(database.dataSource(), "connecthub", settings.environment(), build.version(), database.schemaVersion());
            server = Javalin.create(config -> {
                config.http.prefer405over404 = true;
                config.http.maxRequestSize = RequestValidator.MAX_BODY_BYTES;
                config.jsonMapper(RequestValidator.apiJsonMapper());
                HttpRequestLogging.register(config);
                new GlobalExceptionHandler().register(config);
                OpenApiConfig.register(config, build, moduleConfig.openApiPaths());
                config.routes.get("/actuator/health", ctx -> {
                    boolean up = indicator.databaseUp();
                    ctx.status(up ? 200 : 503).json(Map.of("status", up ? "UP" : "DOWN"));
                });
                // Liveness describes the HTTP process; a database outage affects readiness only.
                config.routes.get("/actuator/health/liveness", ctx -> ctx.json(Map.of("status", "UP")));
                config.routes.get("/actuator/health/readiness", ctx -> {
                    boolean up = indicator.databaseUp();
                    ctx.status(up ? 200 : 503).json(Map.of("status", up ? "UP" : "DOWN"));
                });
                config.routes.get("/actuator/health/environment", ctx -> {
                    if (!settings.diagnosticsEnabled()) {
                        boolean up = indicator.databaseUp();
                        ctx.status(up ? 200 : 503).json(Map.of("status", up ? "UP" : "DOWN"));
                        return;
                    }
                    var health = indicator.health();
                    ctx.status("UP".equals(health.status()) ? 200 : 503).json(Map.of(
                            "status", health.status(), "components", Map.of("runtimeInfo", health)));
                });
                config.routes.get("/actuator/info", ctx -> {
                    var metadata = new java.util.LinkedHashMap<String, Object>(Map.of(
                            "name", "connecthub", "artifact", "connecthub", "group", "org.connecthub", "version", build.version()));
                    if (settings.diagnosticsEnabled()) {
                        metadata.put("commit", build.commit());
                        metadata.put("time", build.time());
                        metadata.put("javalinVersion", "7.3.0");
                        metadata.put("hibernateVersion", org.hibernate.Version.getVersionString());
                    }
                    ctx.json(Map.of("build", metadata, "runtime", indicator.timing()));
                });
                moduleConfig.registerRoutes(config, database.transactions(), requestValidator);
            });
            server.start(settings.port());
            LOG.info("ConnectHub started version={} environment={} port={}", build.version(), settings.environment(), server.port());
            return new ConnectHubApplication(database, server, validator);
        } catch (RuntimeException | Error ex) {
            // Keep the startup failure as the primary exception even if cleanup also fails.
            if (server != null) {
                closeAfterFailure(ex, server::stop);
            }
            if (validator != null) {
                closeAfterFailure(ex, validator::close);
            }
            closeAfterFailure(ex, database::close);
            throw ex;
        }
    }

    private static void closeAfterFailure(Throwable failure, Runnable cleanup) {
        try {
            cleanup.run();
        } catch (RuntimeException | Error cleanupFailure) {
            if (cleanupFailure != failure) {
                failure.addSuppressed(cleanupFailure);
            }
        }
    }

    public int port() {
        return server.port();
    }

    public DatabaseConfig database() {
        return database;
    }

    public RequestValidator validator() {
        return validator;
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        // Stop HTTP requests before releasing validation and database resources.
        // Try-with-resources keeps the original failure if closing another resource fails.
        LOG.info("Stopping ConnectHub");
        try (database; validator) {
            server.stop();
        } catch (RuntimeException | Error ex) {
            LOG.error("ConnectHub shutdown failed", ex);
            throw ex;
        }
        LOG.info("ConnectHub stopped");
    }
}
