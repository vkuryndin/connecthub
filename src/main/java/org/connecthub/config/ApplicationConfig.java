package org.connecthub.config;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/** Runtime settings shared by local, test and container deployments. */
public record ApplicationConfig(String databaseUrl, String databaseUsername,
                                String databasePassword, String environment,
                                int port, List<String> migrationLocations) {
    public ApplicationConfig {
        if (databaseUrl == null || !databaseUrl.startsWith("jdbc:postgresql:")) {
            throw new IllegalArgumentException("Invalid DB_URL");
        }
        if (databaseUsername == null || databaseUsername.isBlank()) {
            throw new IllegalArgumentException("DB_USERNAME must be set");
        }
        if (environment == null || environment.isBlank()) {
            throw new IllegalArgumentException("APP_ENV must be set");
        }
        if (databasePassword == null || databasePassword.isBlank()) {
            throw new IllegalArgumentException("DB_PASSWORD must be set");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Invalid SERVER_PORT");
        }
        migrationLocations = List.copyOf(migrationLocations);
    }

    public static ApplicationConfig fromEnvironment() {
        return fromEnvironment(System.getenv());
    }

    // Explicit input also allows tests to exercise defaults without changing the process environment.
    static ApplicationConfig fromEnvironment(Map<String, String> env) {
        int port;
        try {
            port = Integer.parseInt(env.getOrDefault("SERVER_PORT", "8080"));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid SERVER_PORT", ex);
        }
        return new ApplicationConfig(
                env.getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/connecthub"),
                env.getOrDefault("DB_USERNAME", "appuser"),
                env.get("DB_PASSWORD"), env.getOrDefault("APP_ENV", "local"),
                port,
                List.of("classpath:db/migration"));
    }

    // The record contains credentials; keep its diagnostic representation deliberately limited.
    @Override
    @NotNull
    public String toString() {
        return "ApplicationConfig[environment=" + environment + ", port=" + port + "]";
    }
}
