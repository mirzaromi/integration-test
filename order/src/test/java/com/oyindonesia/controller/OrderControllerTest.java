package com.oyindonesia.controller;

import com.oyindonesia.dto.OrderResponse;
import com.oyindonesia.exception.ServiceException;
import com.oyindonesia.exception.ValidationException;
import com.oyindonesia.model.Order;
import com.oyindonesia.service.OrderService;
import com.oyindonesia.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import spark.HaltException;
import spark.Request;
import spark.Response;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

    @Mock
    private OrderService orderService;

    @Mock
    private Request request;

    @Mock
    private Response response;

    private OrderController controller;

    @BeforeEach
    void setUp() {
        controller = new OrderController(orderService, TestFixtures.gson());
    }

    @Test
    void createOrder_success_returnsOrderResponse() {
        when(request.body()).thenReturn("""
                {"customerName":"Alice","item":"Coffee","quantity":2}
                """);
        var order = new Order(1L, "Alice", "Coffee", 2, Instant.parse("2026-06-01T10:00:00Z"));
        when(orderService.createOrder(any())).thenReturn(order);

        OrderResponse result = controller.createOrder(request, response);

        assertEquals(1L, result.getId());
        assertEquals("Alice", result.getCustomerName());
        verify(response).type("application/json");
        verify(response).status(201);
    }

    @Test
    void createOrder_invalidJson_halts400() {
        when(request.body()).thenReturn("{not-json");

        HaltException ex = assertThrows(HaltException.class, () -> controller.createOrder(request, response));

        assertEquals(400, ex.statusCode());
    }

    @Test
    void createOrder_validationError_halts400() {
        when(request.body()).thenReturn("""
                {"customerName":"Alice","item":"Coffee","quantity":2}
                """);
        when(orderService.createOrder(any()))
                .thenThrow(new ValidationException(List.of("quantity must be greater than 0")));

        HaltException ex = assertThrows(HaltException.class, () -> controller.createOrder(request, response));

        assertEquals(400, ex.statusCode());
    }

    @Test
    void createOrder_serviceError_halts500() {
        when(request.body()).thenReturn("""
                {"customerName":"Alice","item":"Coffee","quantity":2}
                """);
        when(orderService.createOrder(any()))
                .thenThrow(new ServiceException("failed", new RuntimeException("db")));

        HaltException ex = assertThrows(HaltException.class, () -> controller.createOrder(request, response));

        assertEquals(500, ex.statusCode());
    }
}
