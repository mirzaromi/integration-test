package com.oyindonesia.support;

import org.testcontainers.containers.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public final class PostgresTestContainerSupport {

    private static final String POSTGRES_IMAGE = "postgres:14-alpine";

    private PostgresTestContainerSupport() {
    }

    /**
     * Creates a reusable PostgreSQL container using the singleton pattern.
     * The container is started once and reused across tests in the same JVM.
     */
    @SuppressWarnings("resource")
    public static PostgreSQLContainer<?> create() {
        return new PostgreSQLContainer<>(POSTGRES_IMAGE)
                .withReuse(true);
    }

    /**
     * Creates a dedicated database inside the shared container for a specific module.
     * This keeps each module's schema isolated from other modules sharing the same container.
     *
     * @param container    the running PostgreSQL container
     * @param databaseName the name of the new database to create (e.g. "order_db")
     * @return the JDBC URL for the newly created database
     */
    public static String createModuleDatabase(PostgreSQLContainer<?> container,
                                              String databaseName) throws Exception {
        String adminUrl      = container.getJdbcUrl();
        String adminUser     = container.getUsername();
        String adminPassword = container.getPassword();

        try (Connection conn = DriverManager.getConnection(adminUrl, adminUser, adminPassword);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE DATABASE " + databaseName);
        } catch (java.sql.SQLException e) {
            if (!"42P04".equals(e.getSQLState())) {
                throw e;
            }
        }

        // Replace the default "test" database name with the module-specific one
        return adminUrl.replaceFirst("/[^/]+$", "/" + databaseName);
    }
}
