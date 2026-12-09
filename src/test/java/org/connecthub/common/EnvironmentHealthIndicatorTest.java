package org.connecthub.common;

import org.junit.jupiter.api.Test;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class EnvironmentHealthIndicatorTest {
    private static final String TEST_VERSION = "1.2.3";
    private final DataSource dataSource = mock(DataSource.class);
    private final EnvironmentHealthIndicator indicator = new EnvironmentHealthIndicator(dataSource, "connecthub", "test", TEST_VERSION);

    @Test
    void reportsRuntimeAndDatabaseDetails() throws Exception {
        Map<String, Object> database = Map.of("name", "connecthub_test", "version", "19.0",
                "server_address", "172.18.0.2", "server_port", 5432, "client_address", "172.18.0.3");
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        var rows = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true);
        when(rows.getObject(anyString())).thenAnswer(invocation -> database.get(invocation.getArgument(0, String.class)));
        var health = indicator.health();
        assertEquals("UP", health.status());
        assertEquals(TEST_VERSION, health.details().get("version"));
        assertEquals("connecthub", health.details().get("application"));
        assertEquals(database, health.details().get("database"));
        Map<?, ?> runtime = (Map<?, ?>) health.details().get("runtime");
        assertEquals("test", runtime.get("environment"));
        assertNotNull(runtime.get("hostname"));
        assertNotNull(runtime.get("ipAddresses"));
        assertNotNull(runtime.get("javaVersion"));
        verify(connection).close();
        verify(statement).close();
        verify(rows).close();
    }

    @Test
    void reportsDatabaseFailureWithoutExposingException() throws Exception {
        when(dataSource.getConnection()).thenThrow(new SQLException("sensitive connection details"));
        var health = indicator.health();
        assertEquals("DOWN", health.status());
        assertEquals(TEST_VERSION, health.details().get("version"));
        assertEquals(Map.of("status", "DOWN"), health.details().get("database"));
        assertFalse(health.details().toString().contains("sensitive connection details"));
        assertFalse(indicator.databaseUp());
    }

    @Test
    void reportsDatabaseUpWhenConnectionIsValid() throws Exception {
        var connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true);
        assertTrue(indicator.databaseUp());
        verify(connection).close();
    }

    @Test
    void reportsDatabaseDownWhenConnectionIsInvalid() throws Exception {
        var connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(false);
        assertFalse(indicator.databaseUp());
        verify(connection).close();
    }

    @Test
    void reportsDatabaseDownWhenMetadataQueryReturnsNoRows() throws Exception {
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        var rows = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(false);
        var health = indicator.health();
        assertEquals("DOWN", health.status());
        assertEquals(Map.of("status", "DOWN"), health.details().get("database"));
        verify(rows).close();
        verify(statement).close();
        verify(connection).close();
    }
}
