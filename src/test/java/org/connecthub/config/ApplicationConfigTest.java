package org.connecthub.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationConfigTest {
    private static final String URL = "jdbc:postgresql://localhost:5432/connecthub_test";
    private static final String PASSWORD = "test-secret";

    private ApplicationConfig config(String password, int port, List<String> locations) {
        return new ApplicationConfig(URL, "testuser", password, "test", port, locations);
    }

    @Test
    void readsEnvironmentDefaults() {
        var config = ApplicationConfig.fromEnvironment(Map.of("DB_PASSWORD", PASSWORD));
        assertEquals("jdbc:postgresql://localhost:5432/connecthub", config.databaseUrl());
        assertEquals("appuser", config.databaseUsername());
        assertEquals("local", config.environment());
        assertEquals(8080, config.port());
        assertEquals(List.of("classpath:db/migration"), config.migrationLocations());
    }

    @Test
    void readsEnvironmentOverrides() {
        var config = ApplicationConfig.fromEnvironment(Map.of("DB_URL", URL, "DB_USERNAME", "testuser",
                "DB_PASSWORD", PASSWORD, "APP_ENV", "test", "SERVER_PORT", "12345"));
        assertEquals(URL, config.databaseUrl());
        assertEquals("testuser", config.databaseUsername());
        assertEquals(PASSWORD, config.databasePassword());
        assertEquals("test", config.environment());
        assertEquals(12345, config.port());
    }

    @Test
    void diagnosticDefaultsAndExplicitOverrides() {
        assertTrue(ApplicationConfig.fromEnvironment(Map.of("DB_PASSWORD", PASSWORD)).diagnosticsEnabled());
        assertFalse(ApplicationConfig.fromEnvironment(Map.of("DB_PASSWORD", PASSWORD, "APP_ENV", "aws")).diagnosticsEnabled());
        assertFalse(ApplicationConfig.fromEnvironment(Map.of("DB_PASSWORD", PASSWORD, "APP_DIAGNOSTICS_ENABLED", "false")).diagnosticsEnabled());
        assertTrue(ApplicationConfig.fromEnvironment(Map.of("DB_PASSWORD", PASSWORD, "APP_ENV", "aws", "APP_DIAGNOSTICS_ENABLED", "true")).diagnosticsEnabled());
        assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromEnvironment(Map.of("DB_PASSWORD", PASSWORD, "APP_DIAGNOSTICS_ENABLED", "yes")));
    }

    @Test
    void rejectsNonNumericServerPort() {
        var error = assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromEnvironment(
                Map.of("DB_PASSWORD", PASSWORD, "SERVER_PORT", "invalid")));
        assertEquals("Invalid SERVER_PORT", error.getMessage());
    }

    @Test
    void rejectsBlankDatabaseUrl() {
        assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromEnvironment(
                Map.of("DB_PASSWORD", PASSWORD, "DB_URL", " ")));
    }

    @Test
    void rejectsNonPostgreSqlUrl() {
        assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromEnvironment(
                Map.of("DB_PASSWORD", PASSWORD, "DB_URL", "jdbc:h2:mem:test")));
    }

    @Test
    void rejectsBlankDatabaseUsername() {
        assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromEnvironment(
                Map.of("DB_PASSWORD", PASSWORD, "DB_USERNAME", " ")));
    }

    @Test
    void rejectsBlankApplicationEnvironment() {
        assertThrows(IllegalArgumentException.class, () -> ApplicationConfig.fromEnvironment(
                Map.of("DB_PASSWORD", PASSWORD, "APP_ENV", " ")));
    }

    @Test
    void preservesConnectionAndRuntimeSettings() {
        var settings = config(PASSWORD, 8080, List.of("classpath:db/migration"));
        assertEquals(URL, settings.databaseUrl());
        assertEquals("testuser", settings.databaseUsername());
        assertEquals(PASSWORD, settings.databasePassword());
        assertEquals("test", settings.environment());
        assertEquals(8080, settings.port());
        assertEquals(List.of("classpath:db/migration"), settings.migrationLocations());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rejectsMissingOrBlankPassword(String password) {
        var error = assertThrows(IllegalArgumentException.class, () -> config(password, 8080, List.of()));
        assertEquals("DB_PASSWORD must be set", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 65536})
    void rejectsInvalidPort(int port) {
        var error = assertThrows(IllegalArgumentException.class, () -> config(PASSWORD, port, List.of()));
        assertEquals("Invalid SERVER_PORT", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 65535})
    void acceptsValidPortBoundaries(int port) {
        assertEquals(port, config(PASSWORD, port, List.of()).port());
    }

    @Test
    void copiesMigrationLocationsAndPreventsExternalChanges() {
        var locations = new ArrayList<>(List.of("classpath:db/migration"));
        var settings = config(PASSWORD, 8080, locations);
        locations.add("classpath:other");
        assertEquals(List.of("classpath:db/migration"), settings.migrationLocations());
        assertThrows(UnsupportedOperationException.class, () -> settings.migrationLocations().add("other"));
    }

    @Test
    void doesNotExposeDatabaseCredentialsInDiagnosticString() {
        String text = config(PASSWORD, 8080, List.of()).toString();
        assertTrue(text.contains("environment=test"));
        assertTrue(text.contains("port=8080"));
        assertFalse(text.contains(PASSWORD));
        assertFalse(text.contains("testuser"));
        assertFalse(text.contains(URL));
    }
}
