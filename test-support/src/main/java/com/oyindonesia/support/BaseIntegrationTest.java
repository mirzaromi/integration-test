package com.oyindonesia.support;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

public abstract class BaseIntegrationTest {

    protected static final PostgreSQLContainer<?> postgres = PostgresTestContainerSupport.create();
    protected static final RabbitMQContainer rabbit = RabbitMqTestContainerSupport.create();

    static {
        postgres.start();
        rabbit.start();
    }

    protected static void initializeEnvironment(String databaseName) throws Exception {
        String dbUrl = PostgresTestContainerSupport.createModuleDatabase(postgres, databaseName);
        IntegrationTestEnvironment.applyDatabase(postgres, dbUrl);
        IntegrationTestEnvironment.applyRabbitMq(rabbit);
    }

    @AfterAll
    public static void tearDownBase() {
        IntegrationTestEnvironment.clear();
    }
}
