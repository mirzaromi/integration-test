package com.oyindonesia.support;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

public final class RedisTestContainerSupport {

    private static final String REDIS_IMAGE = "redis:7-alpine";

    private RedisTestContainerSupport() {
    }

    @SuppressWarnings("resource")
    public static GenericContainer<?> create() {
        return new GenericContainer<>(DockerImageName.parse(REDIS_IMAGE))
                .withExposedPorts(6379)
                .withReuse(true);
    }
}
