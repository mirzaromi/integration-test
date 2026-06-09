package com.oyindonesia.support;

import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

public final class RabbitMqTestContainerSupport {

    private RabbitMqTestContainerSupport() {
    }

    public static RabbitMQContainer create() {
        return new RabbitMQContainer(DockerImageName.parse("rabbitmq:3.13-management-alpine"));
    }
}
