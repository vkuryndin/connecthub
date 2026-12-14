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
        
        var connection = mock(Connection.class);
        var statement = mock(PreparedStatement.class);
        var rows = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true);
        when(rows.getString("version")).thenReturn("19.0 (Debian)");
        when(rows.getObject("name")).thenReturn("connecthub");
        when(rows.getObject("server_address")).thenReturn("192.168.1.2");
        when(rows.getObject("server_port")).thenReturn(5432);
        when(rows.getObject("client_address")).thenReturn("192.168.1.3");
        var health = indicator.health();
        assertEquals("UP", health.status());
        assertEquals(TEST_VERSION, health.details().get("version"));
        assertEquals("connecthub", health.details().get("application"));
        var database = (Map<?, ?>) health.details().get("database");
        assertEquals("UP", database.get("status"));
        assertEquals("19.0 (Debian)", database.get("version"));
        assertEquals("connecthub", database.get("name"));
        assertEquals("192.168.1.2", database.get("server_address"));
        assertEquals(5432, database.get("server_port"));
        assertEquals("192.168.1.3", database.get("client_address"));
        assertTrue((Long) database.get("latencyMs") >= 0);
        Map<?, ?> runtime = (Map<?, ?>) health.details().get("runtime");
        assertEquals("test", runtime.get("environment"));
        assertFalse(runtime.get("hostname").toString().isBlank());
        assertInstanceOf(java.util.List.class, runtime.get("ipAddresses"));
        assertEquals(System.getProperty("os.name"), runtime.get("os"));
        assertEquals(System.getProperty("os.version"), runtime.get("osVersion"));
        assertEquals(System.getProperty("os.arch"), runtime.get("architecture"));
        assertNotNull(runtime.get("uptimeMs"));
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
