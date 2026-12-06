package org.connecthub;

import io.swagger.v3.oas.models.OpenAPI;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.info.InfoEndpoint;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.connecthub.user.User;
import org.connecthub.user.UserRepository;

import org.connecthub.user.RegistrationRequest;
import org.connecthub.user.UserService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.connecthub.user.ProfileUpdateRequest;

@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "APP_ENV=test",
        "spring.flyway.locations=classpath:db/migration,classpath:db/test-migration"
})
class PostgreSqlIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19.0")
            .withDatabaseName("connecthub_test")
            .withUsername("testuser")
            .withPassword("testpassword");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BuildProperties buildProperties;

    @Autowired
    private OpenAPI openAPI;

    @Autowired
    private InfoEndpoint infoEndpoint;

    @Autowired
    private UserRepository users;

    @Test
    void savesAndFindsUserByUsernameAndEmail() {
        User user = users.save(new User(
                "alice", "alice@example.test", "test-hash", "Alice"));

        assertNotNull(user.getId());
        assertEquals(user.getId(), users.findByUsername("alice").orElseThrow().getId());
        assertEquals(user.getId(), users.findByEmail("alice@example.test").orElseThrow().getId());
    }

    @Test
    void exposesConsistentBuildAndApiVersion() {
        String expectedVersion = buildProperties.getVersion();
        assertNotNull(expectedVersion);
        assertEquals(expectedVersion, openAPI.getInfo().getVersion());
        Map<?, ?> build = (Map<?, ?>) infoEndpoint.info().get("build");
        assertNotNull(build);
        assertEquals(expectedVersion, build.get("version"));
    }

    @Test
    void connectsToPostgreSql19() {
        assertEquals("connecthub_test", jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class));
        assertEquals(19, jdbcTemplate.queryForObject(
                "SELECT current_setting('server_version_num')::integer / 10000", Integer.class));
    }

    @Test
    void appliesFlywayMigration() {
        assertEquals("ok", jdbcTemplate.queryForObject(
                "SELECT value FROM connecthub_test_migration_probe WHERE id = 1", String.class));
    }
    @Test
    void exposesEnvironmentHealthWithoutAuthentication() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + "/actuator/health/environment"))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());

        JSONObject body = new JSONObject(response.body());
        assertEquals("UP", body.getString("status"));
        JSONObject details = body.getJSONObject("components")
                .getJSONObject("runtimeInfo").getJSONObject("details");
        assertEquals("connecthub", details.getString("application"));
        assertEquals(buildProperties.getVersion(), details.getString("version"));
        JSONObject runtime = details.getJSONObject("runtime");
        assertEquals("test", runtime.getString("environment"));
        assertFalse(runtime.getString("hostname").isBlank());
        assertTrue(runtime.has("ipAddresses"));
        JSONObject database = details.getJSONObject("database");
        assertEquals("connecthub_test", database.getString("name"));
        assertTrue(database.getString("version").startsWith("19."));
        assertFalse(database.getString("server_address").isBlank());
        assertEquals(5432, database.getInt("server_port"));
        assertFalse(response.body().contains("testpassword"));
    }

    @Autowired
    private UserService userService;

    @Test
    void registersUserAndStoresPasswordHash() {
        String password = "example-password";

        Long id = userService.register(new RegistrationRequest(
                "Bob", "Bob@example.test", password, "Bob"));

        User saved = users.findByUsername("bob").orElseThrow();

        assertEquals(id, saved.getId());
        assertEquals(id, users.findByEmail("bob@example.test").orElseThrow().getId());
        assertNotEquals(password, saved.getPasswordHash());
        assertTrue(PasswordEncoderFactories.createDelegatingPasswordEncoder()
                .matches(password, saved.getPasswordHash()));
    }

    @Test
    void rejectsDuplicateUsernameAndEmailIgnoringCase() {
        userService.register(new RegistrationRequest(
                "Carol", "Carol@example.test", "example-password", "Carol"));

        var duplicateUsername = assertThrows(ResponseStatusException.class,
                () -> userService.register(new RegistrationRequest(
                        "CAROL", "other@example.test", "example-password", "Other")));

        var duplicateEmail = assertThrows(ResponseStatusException.class,
                () -> userService.register(new RegistrationRequest(
                        "another", "CAROL@example.test", "example-password", "Another")));

        assertEquals(HttpStatus.CONFLICT, duplicateUsername.getStatusCode());
        assertEquals(HttpStatus.CONFLICT, duplicateEmail.getStatusCode());
    }

    @Test
    void persistsUpdatedProfile() {
        Long id = userService.register(new RegistrationRequest(
                "dana", "dana@example.test", "example-password", "Dana"));

        userService.updateOwnProfile(
                "dana", new ProfileUpdateRequest("Dana Smith", "Hello!"));

        var profile = userService.getProfile(id);
        assertEquals("Dana Smith", profile.displayName());
        assertEquals("Hello!", profile.bio());
    }
}
