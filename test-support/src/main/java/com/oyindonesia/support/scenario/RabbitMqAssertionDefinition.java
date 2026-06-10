package com.oyindonesia.support.scenario;

import java.util.Map;

public class RabbitMqAssertionDefinition {

    private String queue;
    private Map<String, Object> message; // expected message fields (supports $response.* placeholders)

    public String getQueue() { return queue; }
    public Map<String, Object> getMessage() { return message; }
}
