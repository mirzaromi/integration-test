package com.oyindonesia.support;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

/**
 * Base class for all integration tests.
 *
 * Responsibilities:
 * - Starts PostgreSQL, RabbitMQ and Redis Testcontainers once via a static initializer
 *   (Singleton Container Pattern) — containers are shared across all test classes
 *   in the same JVM/module.
 * - Provides {@link #initializeEnvironment(String)} to wire the container coordinates
 *   into system properties consumed by the application.
 * - Cleans up system properties after all tests in the class finish.
 *
 * {@code @TestInstance(PER_CLASS)} allows subclasses to use non-static
 * {@code @BeforeAll} / {@code @AfterAll} methods, enabling the template-method
 * pattern in {@link BaseHttpIntegrationTest}.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class BaseIntegrationTest {

    protected static final PostgreSQLContainer<?> postgres = PostgresTestContainerSupport.create();
    protected static final RabbitMQContainer rabbit = RabbitMqTestContainerSupport.create();
    protected static final GenericContainer<?> redis = RedisTestContainerSupport.create();

    static {
        postgres.start();
        rabbit.start();
        redis.start();
    }

    /**
     * Creates the module-specific database schema inside the shared Postgres container
     * and wires all DB + RabbitMQ + Redis coordinates into system properties.
     *
     * @param databaseName the schema name to create (e.g. "order_db", "notification_db")
     */
    protected static void initializeEnvironment(String databaseName) throws Exception {
        String dbUrl = PostgresTestContainerSupport.createModuleDatabase(postgres, databaseName);
        IntegrationTestEnvironment.applyDatabase(postgres, dbUrl);
        IntegrationTestEnvironment.applyRabbitMq(rabbit);
        IntegrationTestEnvironment.applyRedis(redis);
    }

    @AfterAll
    void tearDownBase() {
        IntegrationTestEnvironment.clear();
    }
}
