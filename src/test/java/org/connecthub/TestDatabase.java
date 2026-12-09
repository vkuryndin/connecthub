package org.connecthub;

import org.connecthub.config.ApplicationConfig;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/** Создаёт отдельную схему в указанной БД PostgreSQL. Если адрес БД не задан, запускает PostgreSQL через Testcontainers. */
public final class TestDatabase implements AutoCloseable {
    private final String url;
    private final String user;
    private final String password;
    private final String schema = "test_" + UUID.randomUUID().toString().replace("-", "");
    private final PostgreSQLContainer container;

    private TestDatabase(String url, String user, String password, PostgreSQLContainer container) throws SQLException {
        this.url = url;
        this.user = user;
        this.password = password;
        this.container = container;
        execute("CREATE SCHEMA " + schema);
    }

    public static TestDatabase open() throws SQLException {
        String url = System.getenv("TEST_DB_URL");
        if (url != null) {
            return new TestDatabase(url, System.getenv("TEST_DB_USER"), System.getenv("TEST_DB_PASSWORD"), null);
        }
        var postgres = new PostgreSQLContainer("postgres:19.0")
                .withDatabaseName("connecthub_test").withUsername("testuser").withPassword("testpassword");
        try {
            postgres.start();
            return new TestDatabase(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword(), postgres);
        } catch (SQLException | RuntimeException | Error failure) {
            postgres.close();
            throw failure;
        }
    }

    String schema() { return schema; }

    public ApplicationConfig settings() {
        String separator = url.contains("?") ? "&" : "?";
        return new ApplicationConfig(url + separator + "currentSchema=" + schema, user, password,
                "test", 0, List.of("classpath:db/migration", "classpath:db/test-migration"));
    }

    private void execute(String sql) throws SQLException {
        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    @Override
    public void close() throws SQLException {
        try {
            execute("DROP SCHEMA " + schema + " CASCADE");
        } finally {
            if (container != null) container.close();
        }
    }
}
