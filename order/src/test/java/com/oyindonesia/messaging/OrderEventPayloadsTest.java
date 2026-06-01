package com.oyindonesia.messaging;

import com.oyindonesia.model.Order;
import com.oyindonesia.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderEventPayloadsTest {

    @Test
    void toEvent_andToJsonBytes_containOrderFields() {
        var order = new Order(42L, "Alice", "Coffee", 2, Instant.parse("2026-06-01T10:00:00Z"));

        OrderCreatedEvent event = OrderEventPayloads.toEvent(order);
        byte[] payload = OrderEventPayloads.toJsonBytes(TestFixtures.gson(), event);

        String json = new String(payload, StandardCharsets.UTF_8);
        assertTrue(json.contains("\"orderId\":42"));
        assertTrue(json.contains("\"customerName\":\"Alice\""));
    }
}
