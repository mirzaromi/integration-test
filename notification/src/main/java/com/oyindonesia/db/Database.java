package com.oyindonesia.db;

import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Database {

    private static final Logger log = LoggerFactory.getLogger(Database.class);

    private static final String JDBC_URL = env("DB_URL", "jdbc:postgresql://localhost:5432/notification_db");
    private static final String USER = env("DB_USER", "app");
    private static final String PASSWORD = env("DB_PASSWORD", "app");

    private Database() {
    }

    public static void migrate() {
        log.info("Running Flyway migrations on {}", JDBC_URL);
        try {
            var result = Flyway.configure()
                    .dataSource(JDBC_URL, USER, PASSWORD)
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();
            log.info("Flyway finished: {} migrations applied", result.migrationsExecuted);
        } catch (Exception e) {
            log.error("Flyway migration failed for {}", JDBC_URL, e);
            throw e;
        }
    }

    public static Connection getConnection() throws SQLException {
        log.debug("Opening database connection to {}", JDBC_URL);
        return DriverManager.getConnection(JDBC_URL, USER, PASSWORD);
    }

    private static String env(String key, String defaultValue) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
