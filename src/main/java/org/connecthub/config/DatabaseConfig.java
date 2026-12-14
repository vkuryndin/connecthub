package org.connecthub.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.connecthub.common.TransactionManager;

import java.util.List;
import java.util.Map;

/** Owns the shared connection pool and Hibernate SessionFactory. */
public final class DatabaseConfig implements AutoCloseable {
    private final HikariDataSource dataSource;
    private final SessionFactory sessionFactory;
    private final TransactionManager transactions;
    private final String schemaVersion;

    public DatabaseConfig(ApplicationConfig config, List<Class<?>> entities) {
        // В деталях ошибок PostgreSQL могут быть логин и реферальный код.
        var jdbcProperties = Map.of("logServerErrorDetail", "false");
        // Flyway использует свои соединения без тайм-аутов рабочего пула.
        var flyway = Flyway.configure()
                .jdbcProperties(jdbcProperties)
                .dataSource(config.databaseUrl(), config.databaseUsername(), config.databasePassword())
                .locations(config.migrationLocations().toArray(String[]::new))
                 .load();
        flyway.migrate();
        var current = flyway.info().current();
        schemaVersion = current == null || current.getVersion() == null ? "unknown" : current.getVersion().getVersion();

        HikariConfig pool = new HikariConfig();
        pool.setJdbcUrl(config.databaseUrl());
        pool.setUsername(config.databaseUsername());
        pool.setPassword(config.databasePassword());
        jdbcProperties.forEach(pool::addDataSourceProperty);
        // HikariCP выполняет эти команды один раз при создании физического соединения.
        pool.setConnectionInitSql("""
                SET statement_timeout = '10s';
                SET lock_timeout = '5s';
                SET idle_in_transaction_session_timeout = '15s';
                """);
        pool.setPoolName("connecthub");
        pool.setMaximumPoolSize(10);
        pool.setMinimumIdle(1);
        pool.setConnectionTimeout(5000);
        pool.setValidationTimeout(2000);
        dataSource = new HikariDataSource(pool);
        try {
            Configuration hibernate = new Configuration();
            hibernate.getProperties().put("hibernate.connection.datasource", dataSource);
            hibernate.setProperty("hibernate.hbm2ddl.auto", "validate");
            hibernate.setProperty("hibernate.show_sql", "false");
            entities.forEach(hibernate::addAnnotatedClass);
            sessionFactory = hibernate.buildSessionFactory();
            transactions = new TransactionManager(sessionFactory);
        } catch (RuntimeException | Error ex) {
            try {
                dataSource.close();
            } catch (RuntimeException | Error cleanupFailure) {
                if (cleanupFailure != ex) {
                    ex.addSuppressed(cleanupFailure);
                }
            }
            throw ex;
        }
    }

    public String schemaVersion() { return schemaVersion; }

    public HikariDataSource dataSource() {
        return dataSource;
    }

    public SessionFactory sessionFactory() {
        return sessionFactory;
    }

    public TransactionManager transactions() {
        return transactions;
    }

    @Override
    public void close() {
        try (dataSource) {
            sessionFactory.close();
        }
    }
}
