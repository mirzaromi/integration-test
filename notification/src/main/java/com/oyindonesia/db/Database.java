package com.oyindonesia.db;

import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import java.util.concurrent.atomic.AtomicBoolean;

public final class Database {

    private static final Logger log = LoggerFactory.getLogger(Database.class);
    private static final AtomicBoolean MIGRATED = new AtomicBoolean(false);

    private static final String DEFAULT_JDBC_URL = "jdbc:postgresql://localhost:5432/notification_db";

    private Database() {
    }

    public static void migrate() {
        if (!MIGRATED.compareAndSet(false, true)) {
            return;
        }
        String jdbcUrl = jdbcUrl();
        log.info("Running Flyway migrations on {}", jdbcUrl);
        try {
            var result = Flyway.configure()
                    .dataSource(jdbcUrl, user(), password())
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();
            log.info("Flyway finished: {} migrations applied", result.migrationsExecuted);
        } catch (Exception e) {
            log.error("Flyway migration failed for {}", jdbcUrl, e);
            throw e;
        }
    }

    public static Connection getConnection() throws SQLException {
        String jdbcUrl = jdbcUrl();
        log.debug("Opening database connection to {}", jdbcUrl);
        return DriverManager.getConnection(jdbcUrl, user(), password());
    }

    private static String jdbcUrl() {
        return env("DB_URL", DEFAULT_JDBC_URL);
    }

    private static String user() {
        return env("DB_USER", "app");
    }

    private static String password() {
        return env("DB_PASSWORD", "app");
    }

    private static String env(String key, String defaultValue) {
        String property = System.getProperty(key);
        if (property != null && !property.isBlank()) {
            return property;
        }
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
