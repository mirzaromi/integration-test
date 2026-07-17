package com.oyindonesia.support.scenario;

import java.util.Map;

public class RabbitMqSeedDefinition {
    private String exchange;
    private String routingKey;
    private Map<String, Object> message;

    public String getExchange() {
        return exchange;
    }

    public String getRoutingKey() {
        return routingKey;
    }

    public Map<String, Object> getMessage() {
        return message;
    }
}
