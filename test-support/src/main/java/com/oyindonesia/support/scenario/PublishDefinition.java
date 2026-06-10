package com.oyindonesia.support.scenario;

import java.util.Map;

public class PublishDefinition {

    private String exchange;
    private String exchangeType; // default: "direct"
    private String routingKey;
    private String queue;        // for topology declaration
    private Map<String, Object> message;

    public String getExchange() { return exchange; }
    public String getExchangeType() { return exchangeType != null ? exchangeType : "direct"; }
    public String getRoutingKey() { return routingKey; }
    public String getQueue() { return queue; }
    public Map<String, Object> getMessage() { return message; }
}
