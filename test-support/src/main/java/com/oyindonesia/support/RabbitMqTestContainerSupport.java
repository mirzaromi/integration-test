package com.oyindonesia.support;

import org.testcontainers.containers.RabbitMQContainer;

public final class RabbitMqTestContainerSupport {

    private static final String RABBITMQ_IMAGE = "rabbitmq:3.12-management-alpine";

    private RabbitMqTestContainerSupport() {
    }

    /**
     * Creates a reusable RabbitMQ container using the singleton pattern.
     * The container is started once and reused across tests in the same JVM.
     */
    @SuppressWarnings("resource")
    public static RabbitMQContainer create() {
        return new RabbitMQContainer(RABBITMQ_IMAGE)
                .withReuse(true);
    }
}
