package org.connecthub;

import org.connecthub.config.ApplicationConfig;
import org.connecthub.config.BuildInfo;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
@Testcontainers
class PostgreSqlIntegrationTest {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19.0")
            .withDatabaseName("connecthub_test").withUsername("testuser").withPassword("testpassword");
    private static ConnectHubApplication app;
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @BeforeAll
    static void start() {
        app = ConnectHubApplication.start(new ApplicationConfig(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword(), "test", 0, List.of("classpath:db/migration", "classpath:db/test-migration")));
    }
    @AfterAll
    static void stop() { if (app != null) app.close(); }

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
    void connectsToPostgreSql19() throws Exception {
        assertEquals("connecthub_test", query("SELECT current_database()"));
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
        assertEquals("connecthub_test", db.getString("name"));
        assertTrue(db.getString("version").startsWith("19."));
        assertFalse(db.getString("server_address").isBlank());
        assertEquals(5432, db.getInt("server_port"));
        assertFalse(body.toString().contains("testpassword"));
    }

    private ApplicationConfig testSettings() {
        return new ApplicationConfig(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(),
                "test", 0, List.of("classpath:db/migration", "classpath:db/test-migration"));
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
        try (var instance = ConnectHubApplication.start(testSettings())) {
            instance.database().dataSource().close();
            for (String path : List.of("/actuator/health", "/actuator/health/readiness", "/actuator/health/environment")) {
                var response = get(instance, path);
                assertEquals(503, response.statusCode(), path);
                var body = new JSONObject(response.body());
                assertEquals("DOWN", body.getString("status"), path);
                assertFalse(response.body().contains(POSTGRES.getPassword()));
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
    void closesResourcesAndPreservesDataAcrossApplicationRestart() throws Exception {
        try {
            org.connecthub.config.DatabaseConfig stoppedDatabase;
            try (var instance = ConnectHubApplication.start(testSettings())) {
                stoppedDatabase = instance.database();
                try (var connection = stoppedDatabase.dataSource().getConnection();
                     var statement = connection.prepareStatement("INSERT INTO connecthub_test_migration_probe (id, value) VALUES (2, ?)")) {
                    statement.setString(1, "persisted");
                    assertEquals(1, statement.executeUpdate());
                }
            }
            assertTrue(stoppedDatabase.dataSource().isClosed());
            assertFalse(stoppedDatabase.sessionFactory().isOpen());
            try (var restarted = ConnectHubApplication.start(testSettings())) {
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
}
