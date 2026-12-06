package org.connecthub.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.info.BuildProperties;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Component("runtimeInfo")
public class EnvironmentHealthIndicator implements HealthIndicator {

    private static final String DATABASE_QUERY = """
            SELECT current_database() AS name,
                   current_setting('server_version') AS version,
                   host(inet_server_addr()) AS server_address,
                   inet_server_port() AS server_port,
                   host(inet_client_addr()) AS client_address
            """;

    private final JdbcTemplate jdbcTemplate;
    private final String applicationName;
    private final String runEnvironment;
    private final String applicationVersion;

    public EnvironmentHealthIndicator(JdbcTemplate jdbcTemplate,
                                      @Value("${spring.application.name:connecthub}") String applicationName,
                                      @Value("${APP_ENV:local}") String runEnvironment,
                                      BuildProperties buildProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.applicationName = applicationName;
        this.runEnvironment = runEnvironment;
        this.applicationVersion = buildProperties.getVersion();
    }

    @Override
    public Health health() {
        Map<String, Object> runtime = Map.of(
                "environment", runEnvironment,
                "hostname", hostname(),
                "ipAddresses", ipAddresses(),
                "os", System.getProperty("os.name"),
                "osVersion", System.getProperty("os.version"),
                "architecture", System.getProperty("os.arch"),
                "javaVersion", System.getProperty("java.version"));

        try {
            Map<String, Object> database = jdbcTemplate.queryForMap(DATABASE_QUERY);
            return Health.up()
                    .withDetail("application", applicationName)
                    .withDetail("version", applicationVersion)
                    .withDetail("runtime", runtime)
                    .withDetail("database", database)
                    .build();
        } catch (DataAccessException ex) {
            return Health.down()
                    .withDetail("application", applicationName)
                    .withDetail("version", applicationVersion)
                    .withDetail("runtime", runtime)
                    .withDetail("database", Map.of("status", "DOWN"))
                    .build();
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
