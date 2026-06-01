package com.oyindonesia.messaging;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RabbitMqSettingsTest {

    @Test
    void defaults_matchDockerCompose() {
        var settings = new RabbitMqSettings();

        assertEquals("localhost", settings.host());
        assertEquals(5672, settings.port());
        assertEquals("app", settings.username());
        assertEquals("app", settings.password());
        assertEquals("/", settings.virtualHost());
    }
}
