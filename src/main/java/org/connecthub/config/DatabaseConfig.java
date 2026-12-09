package org.connecthub.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

public final class DatabaseConfig implements AutoCloseable {
    private final HikariDataSource dataSource;
    private final SessionFactory sessionFactory;

    public DatabaseConfig(ApplicationConfig config) {
        HikariConfig pool = new HikariConfig();
        pool.setJdbcUrl(config.databaseUrl());
        pool.setUsername(config.databaseUsername());
        pool.setPassword(config.databasePassword());
        pool.setPoolName("connecthub");
        pool.setMaximumPoolSize(10);
        pool.setMinimumIdle(1);
        pool.setConnectionTimeout(5000);
        pool.setValidationTimeout(2000);
        dataSource = new HikariDataSource(pool);
        try {
            Flyway.configure().dataSource(dataSource)
                    .locations(config.migrationLocations().toArray(String[]::new))
                    .load().migrate();
            Configuration hibernate = new Configuration();
            hibernate.getProperties().put("hibernate.connection.datasource", dataSource);
            hibernate.setProperty("hibernate.hbm2ddl.auto", "validate");
            hibernate.setProperty("hibernate.show_sql", "false");
            // Business entities will be registered here when their model is agreed.
            sessionFactory = hibernate.buildSessionFactory();
        } catch (RuntimeException | Error ex) {
            dataSource.close();
            throw ex;
        }
    }

    public HikariDataSource dataSource() { return dataSource; }
    public SessionFactory sessionFactory() { return sessionFactory; }

    @Override
    public void close() {
        try { sessionFactory.close(); }
        finally { dataSource.close(); }
    }
}
