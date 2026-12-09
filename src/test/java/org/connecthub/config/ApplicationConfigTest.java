package org.connecthub.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationConfigTest {
    private static final String URL = "jdbc:postgresql://localhost:5432/connecthub_test";
    private static final String PASSWORD = "test-secret";

    private ApplicationConfig config(String password, int port, List<String> locations) {
        return new ApplicationConfig(URL, "testuser", password, "test", port, locations);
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
