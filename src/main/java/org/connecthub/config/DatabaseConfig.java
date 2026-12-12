package org.connecthub.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.connecthub.common.TransactionManager;

import java.util.List;

/** Owns the shared connection pool and Hibernate SessionFactory. */
public final class DatabaseConfig implements AutoCloseable {
    private final HikariDataSource dataSource;
    private final SessionFactory sessionFactory;
    private final TransactionManager transactions;

    public DatabaseConfig(ApplicationConfig config, List<Class<?>> entities) {
        HikariConfig pool = new HikariConfig();
        pool.setJdbcUrl(config.databaseUrl());
        pool.setUsername(config.databaseUsername());
        pool.setPassword(config.databasePassword());
        // В деталях ошибок PostgreSQL могут быть логин и реферальный код. Для обработки конфликта хватает имени ограничения.
        pool.addDataSourceProperty("logServerErrorDetail", "false");
        pool.setPoolName("connecthub");
        pool.setMaximumPoolSize(10);
        pool.setMinimumIdle(1);
        pool.setConnectionTimeout(5000);
        pool.setValidationTimeout(2000);
        dataSource = new HikariDataSource(pool);
        try {
            // Migrate first, then validate the mapped schema before accepting HTTP traffic.
            Flyway.configure().dataSource(dataSource)
                    .locations(config.migrationLocations().toArray(String[]::new))
                    .load().migrate();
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
