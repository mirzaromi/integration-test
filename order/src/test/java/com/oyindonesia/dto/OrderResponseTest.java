package com.oyindonesia.dto;

import com.oyindonesia.model.Order;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderResponseTest {

    @Test
    void from_mapsAllFields() {
        var order = new Order(1L, "Alice", "Coffee", 2, Instant.parse("2026-06-01T10:00:00Z"));

        OrderResponse response = OrderResponse.from(order);

        assertEquals(1L, response.getId());
        assertEquals("Alice", response.getCustomerName());
        assertEquals("Coffee", response.getItem());
        assertEquals(2, response.getQuantity());
        assertEquals(Instant.parse("2026-06-01T10:00:00Z"), response.getCreatedAt());
    }
}
