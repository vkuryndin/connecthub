package org.connecthub;

import io.swagger.v3.oas.models.OpenAPI;
import org.connecthub.user.ReferralRegistration;
import org.connecthub.user.UserApi;
import org.connecthub.user.UserRepository;
import org.connecthub.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;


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

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository users;

    @MockitoBean
    private ReferralRegistration referrals;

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


    @Test
    void registersAndUpdatesAUserAndFindsTheProfile() {
        var account = userService.register(new UserApi.Registration(
                "Alice", "Alice@example.test", "example-pass", " Alice ", null));

        assertEquals("alice", account.username());
        assertEquals("alice@example.test", account.email());
        assertTrue(PasswordEncoderFactories.createDelegatingPasswordEncoder()
                .matches("example-pass", users.findById(account.id()).orElseThrow().getPasswordHash()));

        var updated = userService.updateOwnProfile("ALICE", new UserApi.ProfileUpdate("Alice Smith", " hello "));
        assertEquals("hello", updated.bio());
        assertEquals("Alice Smith", userService.profile(account.id()).displayName());
        assertEquals("Alice Smith", userService.ownProfile("alice").displayName());
        assertEquals(account.id(), userService.search("SMITH", 0, 1).getContent().get(0).id());
        verifyNoInteractions(referrals);

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> userService.register(new UserApi.Registration(
                        "ALICE", "different@example.test", "example-pass", "Alice", null))).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> userService.register(new UserApi.Registration(
                        "Different", "ALICE@example.test", "example-pass", "Alice", null))).getStatusCode());
    }

    @Test
    void handsOffValidReferralAndRollsBackRejectedRegistration() {
        var account = userService.register(new UserApi.Registration(
                "invited", "invited@example.test", "example-pass", "Invited", " DemoCode "));
        verify(referrals).redeem("DemoCode", account.id());

        doThrow(new ReferralRegistration.InvalidCode()).when(referrals).redeem(eq("invalid"), anyLong());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> userService.register(new UserApi.Registration(
                        "rejected", "rejected@example.test", "example-pass", "Rejected", "invalid"))).getStatusCode());
        assertFalse(users.existsByUsername("rejected"));
    }
}
