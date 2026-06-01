package com.oyindonesia.messaging;

import com.rabbitmq.client.ConnectionFactory;

public class RabbitMqSettings {

    public String host() {
        return env("RABBITMQ_HOST", "localhost");
    }

    public int port() {
        return Integer.parseInt(env("RABBITMQ_PORT", "5672"));
    }

    public String username() {
        return env("RABBITMQ_USER", "app");
    }

    public String password() {
        return env("RABBITMQ_PASSWORD", "app");
    }

    public String virtualHost() {
        return env("RABBITMQ_VHOST", "/");
    }

    public ConnectionFactory createConnectionFactory() {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(host());
        factory.setPort(port());
        factory.setUsername(username());
        factory.setPassword(password());
        factory.setVirtualHost(virtualHost());
        return factory;
    }

    private static String env(String key, String defaultValue) {
        String property = System.getProperty(key);
        if (property != null && !property.isBlank()) {
            return property;
        }
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
