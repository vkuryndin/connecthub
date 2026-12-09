package org.connecthub.config;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

public record ApplicationConfig(String databaseUrl, String databaseUsername,
                                String databasePassword, String environment,
                                int port, List<String> migrationLocations) {
    public ApplicationConfig {
        if (databasePassword == null || databasePassword.isBlank()) {
            throw new IllegalArgumentException("DB_PASSWORD must be set");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Invalid SERVER_PORT");
        }
        migrationLocations = List.copyOf(migrationLocations);
    }

    public static ApplicationConfig fromEnvironment() {
        Map<String, String> env = System.getenv();
        return new ApplicationConfig(
                env.getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/connecthub"),
                env.getOrDefault("DB_USERNAME", "appuser"),
                env.get("DB_PASSWORD"), env.getOrDefault("APP_ENV", "local"),
                Integer.parseInt(env.getOrDefault("SERVER_PORT", "8080")),
                List.of("classpath:db/migration"));
    }

    @Override
    @NotNull
    public String toString() {
        return "ApplicationConfig[environment=" + environment + ", port=" + port + "]";
    }
}
