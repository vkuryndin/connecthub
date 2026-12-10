package org.connecthub;

import io.javalin.config.JavalinConfig;
import org.connecthub.common.TransactionManager;
import org.connecthub.common.logging.HttpRequestLogging;
import org.connecthub.config.ApplicationModule;
import org.connecthub.config.BuildInfo;
import org.connecthub.config.RequestValidator;
import org.connecthub.friendship.FriendshipModule;
import org.connecthub.user.UserModule;
import org.hibernate.Session;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
class PostgreSqlIntegrationTest {
    private static TestDatabase database;
    private static ConnectHubApplication app;
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @BeforeAll
    static void start() throws Exception {
        database = TestDatabase.open();
        app = ConnectHubApplication.start(database.settings(),
                List.of(new ProbeModule(), new UserModule(), new FriendshipModule()));
    }

    @AfterAll
    static void stop() throws Exception {
        try {
            if (app != null) app.close();
        } finally {
            if (database != null) database.close();
        }
    }

    private HttpResponse<String> get(String path) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + path))
                .timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    private JSONObject getJson(String path) throws Exception {
        var response = get(path);
        assertEquals(200, response.statusCode(), path);
        return new JSONObject(response.body());
    }
    private Object query(String sql) throws Exception {
        try (var c = app.database().dataSource().getConnection(); var s = c.createStatement(); var r = s.executeQuery(sql)) {
            assertTrue(r.next());
            return r.getObject(1);
        }
    }

    @Test
    void acceptsFriendRequestThroughRegisteredRoute() throws Exception {
        String path = "/api/friend-requests/{requestId}/accept";
        assertTrue(getJson("/v3/api-docs").getJSONObject("paths").getJSONObject(path).has("post"));

        assertNotNull(query("""
                INSERT INTO friend_requests (id, sender_id, recipient_id, status)
                VALUES ('accept-test', 'U2', 'U3', 'pending') RETURNING id
                """));
        var uri = URI.create("http://127.0.0.1:" + app.port() + path.replace("{requestId}", "accept-test"));
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
                .header("X-User-Id", "U3").POST(HttpRequest.BodyPublishers.noBody()).build();

        for (int attempt = 0; attempt < 2; attempt++) {
            var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode(), response.body());
            assertEquals("accepted", new JSONObject(response.body()).getString("status"));
        }
        assertEquals("accepted", query("SELECT status FROM friend_requests WHERE id = 'accept-test'"));
        assertEquals(1L, query("SELECT count(*) FROM friendships WHERE user_low_id = 'U2' AND user_high_id = 'U3'"));
    }

    @Test
    void exposesConsistentBuildAndApiVersion() throws Exception {
        String version = BuildInfo.load().version();
        assertEquals(version, getJson("/v3/api-docs").getJSONObject("info").getString("version"));
        assertEquals(200, get("/v3/api-docs.yaml").statusCode());
        assertEquals(version, getJson("/actuator/info").getJSONObject("build").getString("version"));
        assertEquals(200, get("/swagger-ui/index.html").statusCode());
        assertTrue(get("/swagger-ui/index.html").body().contains("SwaggerUIBundle"));
        assertEquals(200, get("/swagger-ui/swagger-ui-bundle.js").statusCode());
        assertEquals(200, get("/swagger-ui/swagger-ui.css").statusCode());
    }
    @Test
    void returnsUniqueRequestIdsFromApplication() throws Exception {
        var first = get("/actuator/health");
        var second = get("/actuator/health");
        assertEquals(200, first.statusCode());
        assertEquals(200, second.statusCode());
        String firstId = first.headers().firstValue(HttpRequestLogging.HEADER).orElseThrow();
        String secondId = second.headers().firstValue(HttpRequestLogging.HEADER).orElseThrow();
        assertEquals(firstId, UUID.fromString(firstId).toString());
        assertEquals(secondId, UUID.fromString(secondId).toString());
        assertNotEquals(firstId, secondId);
    }

    @Test
    void connectsToPostgreSql19() throws Exception {
        assertEquals(database.schema(), query("SELECT current_schema()"));
        assertEquals(19, query("SELECT current_setting('server_version_num')::integer / 10000"));
        assertTrue(app.database().sessionFactory().isOpen());
    }
    @Test
    void appliesFlywayMigration() throws Exception {
        assertEquals("ok", query("SELECT value FROM connecthub_test_migration_probe WHERE id = 1"));
    }
    @Test
    void exposesEnvironmentHealthWithoutAuthentication() throws Exception {
        for (String path : List.of("/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness")) {
            assertEquals("UP", getJson(path).getString("status"));
        }
        var body = getJson("/actuator/health/environment");
        assertEquals("UP", body.getString("status"));
        var details = body.getJSONObject("components").getJSONObject("runtimeInfo").getJSONObject("details");
        assertEquals("connecthub", details.getString("application"));
        assertEquals(BuildInfo.load().version(), details.getString("version"));
        var runtime = details.getJSONObject("runtime");
        assertEquals("test", runtime.getString("environment"));
        assertFalse(runtime.getString("hostname").isBlank());
        assertTrue(runtime.has("ipAddresses"));
        var db = details.getJSONObject("database");
        assertEquals(query("SELECT current_database()"), db.getString("name"));
        assertTrue(db.getString("version").startsWith("19."));
        assertFalse(db.getString("server_address").isBlank());
        assertEquals(query("SELECT inet_server_port()"), db.getInt("server_port"));
        assertFalse(body.toString().contains(database.settings().databasePassword()));
    }

    private HttpResponse<String> get(ConnectHubApplication instance, String path) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + instance.port() + path))
                .timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    public record ValidationInput(@jakarta.validation.constraints.NotBlank String login) { }

    @Test
    void initializesValidationAlongsideHibernateAndJavalin() {
        var valid = new ValidationInput("test-login");
        assertSame(valid, app.validator().validate(valid));
        assertThrows(jakarta.validation.ConstraintViolationException.class,
                () -> app.validator().validate(new ValidationInput(" ")));
    }

    @Test
    void reportsDatabaseFailureWithoutMarkingServerAsDead() throws Exception {
        // Separate application instance: leave the shared test fixture intact.
        try (var instance = ConnectHubApplication.start(database.settings())) {
            instance.database().dataSource().close();
            for (String path : List.of("/actuator/health", "/actuator/health/readiness", "/actuator/health/environment")) {
                var response = get(instance, path);
                assertEquals(503, response.statusCode(), path);
                var body = new JSONObject(response.body());
                assertEquals("DOWN", body.getString("status"), path);
                assertFalse(response.body().contains(database.settings().databasePassword()));
                if (path.endsWith("/environment")) {
                    assertEquals("DOWN", body.getJSONObject("components").getJSONObject("runtimeInfo")
                            .getJSONObject("details").getJSONObject("database").getString("status"));
                }
            }
            var liveness = get(instance, "/actuator/health/liveness");
            assertEquals(200, liveness.statusCode());
            assertEquals("UP", new JSONObject(liveness.body()).getString("status"));
        }
    }

    @Test
    void repeatedCloseIsSafe() {
        var instance = ConnectHubApplication.start(database.settings());
        try (instance) {
            instance.close();
        }
        assertTrue(instance.database().dataSource().isClosed());
        assertFalse(instance.database().sessionFactory().isOpen());
    }

    @Test
    void closesResourcesAndPreservesDataAcrossApplicationRestart() throws Exception {
        try {
            org.connecthub.config.DatabaseConfig stoppedDatabase;
            try (var instance = ConnectHubApplication.start(database.settings())) {
                stoppedDatabase = instance.database();
                try (var connection = stoppedDatabase.dataSource().getConnection();
                     var statement = connection.prepareStatement("INSERT INTO connecthub_test_migration_probe (id, value) VALUES (2, ?)")) {
                    statement.setString(1, "persisted");
                    assertEquals(1, statement.executeUpdate());
                }
            }
            assertTrue(stoppedDatabase.dataSource().isClosed());
            assertFalse(stoppedDatabase.sessionFactory().isOpen());
            try (var restarted = ConnectHubApplication.start(database.settings())) {
                var response = get(restarted, "/actuator/health");
                assertEquals(200, response.statusCode());
                assertEquals("UP", new JSONObject(response.body()).getString("status"));
                try (var connection = restarted.database().dataSource().getConnection();
                     var statement = connection.prepareStatement("SELECT value FROM connecthub_test_migration_probe WHERE id = 2");
                     var result = statement.executeQuery()) {
                    assertTrue(result.next());
                    assertEquals("persisted", result.getString(1));
                }
            }
        } finally {
            try (var connection = app.database().dataSource().getConnection();
                 var statement = connection.prepareStatement("DELETE FROM connecthub_test_migration_probe WHERE id = 2")) {
                statement.executeUpdate();
            }
        }
    }

    // A test-only module uses the existing Flyway probe table. It is not registered in production.
    private static final class ProbeModule implements ApplicationModule {
        public List<Class<?>> entities() { return List.of(InfrastructureProbe.class); }

        public void registerRoutes(JavalinConfig config, TransactionManager transactions, RequestValidator validator) {
            config.routes.get("/api/test-probe", ctx -> ctx.json(Map.of("value", transactions.execute(session ->
                    session.find(InfrastructureProbe.class, 1).getValue()))));
        }

        public Map<String, Map<String, Object>> openApiPaths() {
            return Map.of("/api/test-probe", Map.of("get", Map.of("responses",
                    Map.of("200", Map.of("description", "Test probe")))));
        }
    }

    @Test
    void registersModuleEntitiesRoutesAndApiDescription() throws Exception {
        assertNotNull(app.database().sessionFactory().getMetamodel().entity(InfrastructureProbe.class));
        assertEquals("ok", getJson("/api/test-probe").getString("value"));
        assertTrue(getJson("/v3/api-docs").getJSONObject("paths")
                .getJSONObject("/api/test-probe").has("get"));
    }

    @Test
    void commitsBothChangesAndClosesSession() throws Exception {
        var usedSession = new AtomicReference<Session>();
        try {
            String result = app.database().transactions().execute(session -> {
                usedSession.set(session);
                assertTrue(session.getTransaction().isActive());
                session.persist(new InfrastructureProbe(31, "first"));
                session.persist(new InfrastructureProbe(32, "second"));
                return "committed";
            });
            assertEquals("committed", result);
            assertFalse(usedSession.get().isOpen());
            assertEquals(2L, query("SELECT count(*) FROM connecthub_test_migration_probe WHERE id IN (31,32)"));
            app.database().transactions().execute(session -> {
                assertNotSame(usedSession.get(), session);
                var first = session.find(InfrastructureProbe.class, 31);
                var second = session.find(InfrastructureProbe.class, 32);
                assertEquals(Integer.valueOf(31), first.getId());
                assertEquals("first", first.getValue());
                assertEquals(Integer.valueOf(32), second.getId());
                assertEquals("second", second.getValue());
                return null;
            });
        } finally { deleteProbes(31, 32); }
    }

    @Test
    void rollsBackFlushedChangesWhenBusinessOperationFails() throws Exception {
        var usedSession = new AtomicReference<Session>();
        var failure = new IllegalStateException("business failure");
        try {
            assertSame(failure, assertThrows(IllegalStateException.class, () ->
                    app.database().transactions().execute(session -> {
                        usedSession.set(session);
                        session.persist(new InfrastructureProbe(41, "first"));
                        session.persist(new InfrastructureProbe(42, "second"));
                        session.flush();
                        throw failure;
                    })));
            assertNotNull(usedSession.get());
            assertFalse(usedSession.get().isOpen());
            assertEquals(0L, query("SELECT count(*) FROM connecthub_test_migration_probe WHERE id IN (41,42)"));
        } finally { deleteProbes(41, 42); }
    }

    @Test
    void rollsBackEarlierWriteWhenDatabaseConstraintFailsAtCommit() throws Exception {
        var usedSession = new AtomicReference<Session>();
        try {
            var failure = assertThrows(RuntimeException.class, () ->
                    app.database().transactions().execute(session -> {
                        usedSession.set(session);
                        session.persist(new InfrastructureProbe(51, "first"));
                        session.flush();
                        // ID 1 already exists. Hibernate flushes this insert on commit.
                        session.persist(new InfrastructureProbe(1, "duplicate"));
                        return null;
                    }));
            assertTrue(isUniqueViolation(failure), () -> "Expected SQLSTATE 23505: " + failure);
            assertNotNull(usedSession.get());
            assertFalse(usedSession.get().isOpen());
            assertEquals(0L, query("SELECT count(*) FROM connecthub_test_migration_probe WHERE id = 51"));
            assertEquals("ok", query("SELECT value FROM connecthub_test_migration_probe WHERE id = 1"));
        } finally { deleteProbes(51, 52); }
    }

    private static boolean isUniqueViolation(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.sql.SQLException sql && "23505".equals(sql.getSQLState())) return true;
        }
        return false;
    }

    private void deleteProbes(int first, int second) throws Exception {
        try (var connection = app.database().dataSource().getConnection();
             var statement = connection.prepareStatement("DELETE FROM connecthub_test_migration_probe WHERE id IN (?,?)")) {
            statement.setInt(1, first);
            statement.setInt(2, second);
            statement.executeUpdate();
        }
    }
}
