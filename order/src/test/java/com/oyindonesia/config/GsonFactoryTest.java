package com.oyindonesia.config;

import com.oyindonesia.model.Order;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertTrue;

class GsonFactoryTest {

    @Test
    void create_serializesInstantAsString() {
        var gson = GsonFactory.create();
        var order = new Order(1L, "Alice", "Coffee", 2, Instant.parse("2026-06-01T12:00:00Z"));

        String json = gson.toJson(order);

        assertTrue(json.contains("2026-06-01T12:00:00Z"));
    }
}
