package org.connecthub.common;

import javax.sql.DataSource;
import java.lang.management.ManagementFactory;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Lightweight readiness check and sanitized diagnostics. */
public class EnvironmentHealthIndicator {
    private static final String DATABASE_QUERY = "SELECT current_setting('server_version') AS version";
    private final DataSource dataSource;
    private final String applicationName;
    private final String runEnvironment;
    private final String applicationVersion;
    private final String schemaVersion;

    public EnvironmentHealthIndicator(DataSource dataSource, String applicationName,
                                      String runEnvironment, String applicationVersion) {
        this(dataSource, applicationName, runEnvironment, applicationVersion, "unknown");
    }

    public EnvironmentHealthIndicator(DataSource dataSource, String applicationName,
                                      String runEnvironment, String applicationVersion, String schemaVersion) {
        this.dataSource = dataSource;
        this.applicationName = applicationName;
        this.runEnvironment = runEnvironment;
        this.applicationVersion = applicationVersion;
        this.schemaVersion = schemaVersion;
    }

    public record Health(String status, Map<String, Object> details) { }

    public boolean databaseUp() {
        try (var connection = dataSource.getConnection()) {
            return connection.isValid(2);
        } catch (SQLException ex) {
            return false;
        }
    }

    public Map<String, Object> timing() {
        var runtime = ManagementFactory.getRuntimeMXBean();
        return Map.of("uptimeMs", runtime.getUptime(), "startupTime", Instant.ofEpochMilli(runtime.getStartTime()).toString(),
                "serverTime", Instant.now().toString(), "environment", runEnvironment);
    }

    public Health health() {
        var runtime = new LinkedHashMap<String, Object>(timing());
        runtime.put("javaVersion", System.getProperty("java.version"));
        var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        runtime.put("heapUsedBytes", heap.getUsed());
        if (heap.getMax() > 0) runtime.put("heapMaxBytes", heap.getMax());
        runtime.put("threads", ManagementFactory.getThreadMXBean().getThreadCount());
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
            double cpu = os.getProcessCpuLoad();
            if (Double.isFinite(cpu) && cpu >= 0) runtime.put("processCpuPercent", Math.min(100.0, cpu * 100));
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("application", applicationName);
        details.put("version", applicationVersion);
        details.put("runtime", runtime);
        try (var connection = dataSource.getConnection();
             var statement = connection.prepareStatement(DATABASE_QUERY)) {
            statement.setQueryTimeout(3);
            long started = System.nanoTime();
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) throw new SQLException("Missing database metadata");
                var database = new LinkedHashMap<String, Object>();
                database.put("status", "UP");
                database.put("version", rows.getString("version"));
                database.put("latencyMs", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
                database.put("schemaVersion", schemaVersion);
                details.put("database", database);
                return new Health("UP", details);
            }
        } catch (SQLException ex) {
            details.put("database", Map.of("status", "DOWN"));
            return new Health("DOWN", details);
        }
    }
}
