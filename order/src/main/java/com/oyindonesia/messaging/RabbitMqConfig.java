package com.oyindonesia.messaging;

public final class RabbitMqConfig {

    public static final String ORDER_EXCHANGE = "order.exchange";
    public static final String ORDER_CREATED_QUEUE = "notification.order-created";
    public static final String ORDER_CREATED_ROUTING_KEY = "order.created";

    private RabbitMqConfig() {
    }
}
