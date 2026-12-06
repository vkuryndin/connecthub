package org.connecthub.common;

import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.info.BuildProperties;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EnvironmentHealthIndicatorTest {

    private static final String TEST_VERSION = "1.2.3";

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final EnvironmentHealthIndicator indicator =
            new EnvironmentHealthIndicator(jdbcTemplate, "connecthub", "test", buildProperties());

    private static BuildProperties buildProperties() {
        Properties properties = new Properties();
        properties.setProperty("version", TEST_VERSION);
        return new BuildProperties(properties);
    }

    @Test
    void reportsRuntimeAndDatabaseDetails() {
        Map<String, Object> database = Map.of(
                "name", "connecthub_test", "version", "19.0",
                "server_address", "172.18.0.2", "server_port", 5432,
                "client_address", "172.18.0.3");
        when(jdbcTemplate.queryForMap(anyString())).thenReturn(database);

        Health health = indicator.health();
        assertNotNull(health);
        assertEquals(Status.UP, health.getStatus());
        assertEquals(TEST_VERSION, health.getDetails().get("version"));
        assertEquals("connecthub", health.getDetails().get("application"));
        assertEquals(database, health.getDetails().get("database"));
        Map<?, ?> runtime = (Map<?, ?>) health.getDetails().get("runtime");
        assertEquals("test", runtime.get("environment"));
        assertNotNull(runtime.get("hostname"));
        assertNotNull(runtime.get("ipAddresses"));
        assertNotNull(runtime.get("javaVersion"));
    }

    @Test
    void reportsDatabaseFailureWithoutExposingException() {
        when(jdbcTemplate.queryForMap(anyString()))
                .thenThrow(new DataAccessResourceFailureException("sensitive connection details"));

        Health health = indicator.health();
        assertNotNull(health);
        assertEquals(Status.DOWN, health.getStatus());
        assertEquals(TEST_VERSION, health.getDetails().get("version"));
        assertEquals(Map.of("status", "DOWN"), health.getDetails().get("database"));
        assertFalse(health.getDetails().toString().contains("sensitive connection details"));
    }
}
