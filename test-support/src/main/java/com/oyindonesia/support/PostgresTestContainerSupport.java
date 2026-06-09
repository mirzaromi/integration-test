package com.oyindonesia.support;

import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class PostgresTestContainerSupport {

    private PostgresTestContainerSupport() {
    }

    public static PostgreSQLContainer<?> create() {
        return new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"))
                .withDatabaseName("app")
                .withUsername("app")
                .withPassword("app");
    }

    public static String createModuleDatabase(PostgreSQLContainer<?> postgres, String databaseName)
            throws SQLException {
        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        );
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + databaseName);
        }
        return jdbcUrlForDatabase(postgres, databaseName);
    }

    public static String jdbcUrlForDatabase(PostgreSQLContainer<?> postgres, String databaseName) {
        return "jdbc:postgresql://%s:%d/%s".formatted(
                postgres.getHost(),
                postgres.getFirstMappedPort(),
                databaseName
            );
    }
}
