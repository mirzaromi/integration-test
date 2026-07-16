package com.oyindonesia.support;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

import java.util.ArrayList;
import java.util.List;

public final class IntegrationTestEnvironment {

    private static final List<String> PROPERTY_KEYS = new ArrayList<>();

    private IntegrationTestEnvironment() {
    }

    public static void applyDatabase(PostgreSQLContainer<?> postgres, String jdbcUrl) {
        setProperty("DB_URL", jdbcUrl);
        setProperty("DB_USER", postgres.getUsername());
        setProperty("DB_PASSWORD", postgres.getPassword());
    }

    public static void applyRabbitMq(RabbitMQContainer rabbit) {
        setProperty("RABBITMQ_HOST", rabbit.getHost());
        setProperty("RABBITMQ_PORT", String.valueOf(rabbit.getAmqpPort()));
        setProperty("RABBITMQ_USER", rabbit.getAdminUsername());
        setProperty("RABBITMQ_PASSWORD", rabbit.getAdminPassword());
        setProperty("RABBITMQ_VHOST", "/");
    }

    public static void applyRedis(GenericContainer<?> redis) {
        setProperty("REDIS_HOST", redis.getHost());
        setProperty("REDIS_PORT", String.valueOf(redis.getMappedPort(6379)));
    }

    public static void clear() {
        for (String key : PROPERTY_KEYS) {
            System.clearProperty(key);
        }
        PROPERTY_KEYS.clear();
    }

    private static void setProperty(String key, String value) {
        System.setProperty(key, value);
        if (!PROPERTY_KEYS.contains(key)) {
            PROPERTY_KEYS.add(key);
        }
    }
}
