package org.connecthub.common;

import javax.sql.DataSource;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Lightweight readiness check and detailed diagnostics for the integration environment. */
public class EnvironmentHealthIndicator {

    private static final String DATABASE_QUERY = """
            SELECT current_database() AS name,
                   current_setting('server_version') AS version,
                   host(inet_server_addr()) AS server_address,
                   inet_server_port() AS server_port,
                   host(inet_client_addr()) AS client_address
            """;

    private final DataSource dataSource;
    private final String applicationName;
    private final String runEnvironment;
    private final String applicationVersion;

    public EnvironmentHealthIndicator(DataSource dataSource, String applicationName,
                                      String runEnvironment, String applicationVersion) {
        this.dataSource = dataSource;
        this.applicationName = applicationName;
        this.runEnvironment = runEnvironment;
        this.applicationVersion = applicationVersion;
    }

    public record Health(String status, Map<String, Object> details) { }

    public boolean databaseUp() {
        try (var connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (SQLException ex) {
            return false;
        }
    }

    public Health health() {
        Map<String, Object> runtime = Map.of(
                "environment", runEnvironment,
                "hostname", hostname(),
                "ipAddresses", ipAddresses(),
                "os", System.getProperty("os.name"),
                "osVersion", System.getProperty("os.version"),
                "architecture", System.getProperty("os.arch"),
                "javaVersion", System.getProperty("java.version"));
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("application", applicationName);
        details.put("version", applicationVersion);
        details.put("runtime", runtime);
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(DATABASE_QUERY)) {
            statement.setQueryTimeout(3);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("Missing database metadata");
                }
                Map<String, Object> database = new LinkedHashMap<>();
                for (String column : List.of("name", "version", "server_address", "server_port", "client_address")) {
                    database.put(column, rows.getObject(column));
                }
                details.put("database", database);
                return new Health("UP", details);
            }
        } catch (SQLException ex) {
            // Preserve runtime details without returning connection strings or SQL errors.
            details.put("database", Map.of("status", "DOWN"));
            return new Health("DOWN", details);
        }
    }

    private static String hostname() {
        String hostname = System.getenv("HOSTNAME");
        if (hostname == null || hostname.isBlank()) {
            hostname = System.getenv("COMPUTERNAME");
        }
        if (hostname != null && !hostname.isBlank()) {
            return hostname;
        }
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException ex) {
            return "unknown";
        }
    }

    private static List<String> ipAddresses() {
        try (Stream<NetworkInterface> interfaces = NetworkInterface.networkInterfaces()) {
            return interfaces.flatMap(NetworkInterface::inetAddresses)
                    .filter(address -> !address.isLoopbackAddress())
                    .filter(address -> !address.isLinkLocalAddress())
                    .map(InetAddress::getHostAddress)
                    .distinct()
                    .sorted()
                    .toList();
        } catch (SocketException ex) {
            return List.of();
        }
    }
}
