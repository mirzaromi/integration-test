package com.oyindonesia.messaging;

import com.google.gson.Gson;
import com.oyindonesia.model.Order;

import java.nio.charset.StandardCharsets;

public final class OrderEventPayloads {

    private OrderEventPayloads() {
    }

    public static OrderCreatedEvent toEvent(Order order) {
        return new OrderCreatedEvent(
                order.getId(),
                order.getCustomerName(),
                order.getItem(),
                order.getQuantity()
        );
    }

    public static byte[] toJsonBytes(Gson gson, OrderCreatedEvent event) {
        return gson.toJson(event).getBytes(StandardCharsets.UTF_8);
    }
}
