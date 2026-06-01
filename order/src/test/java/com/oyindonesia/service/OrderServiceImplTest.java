package com.oyindonesia.service;

import com.oyindonesia.exception.ServiceException;
import com.oyindonesia.exception.ValidationException;
import com.oyindonesia.messaging.OrderEventPublisher;
import com.oyindonesia.model.Order;
import com.oyindonesia.repository.OrderRepository;
import com.oyindonesia.support.TestFixtures;
import com.oyindonesia.validation.RequestValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private RequestValidator requestValidator;

    @Mock
    private OrderEventPublisher orderEventPublisher;

    @InjectMocks
    private OrderServiceImpl orderService;

    @Test
    void createOrder_success() throws SQLException {
        var request = TestFixtures.validCreateOrderRequest();
        var order = new Order(1L, "Alice", "Coffee", 2, Instant.parse("2026-06-01T10:00:00Z"));

        when(requestValidator.validate(any())).thenReturn(List.of());
        when(orderRepository.create("Alice", "Coffee", 2)).thenReturn(order);

        Order result = orderService.createOrder(request);

        assertEquals(1L, result.getId());
        verify(orderEventPublisher).publishOrderCreated(order);
    }

    @Test
    void createOrder_validationFails() {
        var request = TestFixtures.validCreateOrderRequest();
        when(requestValidator.validate(any())).thenReturn(List.of("customerName must not be blank"));

        assertThrows(ValidationException.class, () -> orderService.createOrder(request));
    }

    @Test
    void createOrder_databaseFails() throws SQLException {
        var request = TestFixtures.validCreateOrderRequest();
        when(requestValidator.validate(any())).thenReturn(List.of());
        when(orderRepository.create(eq("Alice"), eq("Coffee"), eq(2))).thenThrow(new SQLException("db down"));

        assertThrows(ServiceException.class, () -> orderService.createOrder(request));
    }

    @Test
    void createOrder_publishFails() throws SQLException {
        var request = TestFixtures.validCreateOrderRequest();
        var order = new Order(1L, "Alice", "Coffee", 2, Instant.now());

        when(requestValidator.validate(any())).thenReturn(List.of());
        when(orderRepository.create(eq("Alice"), eq("Coffee"), eq(2))).thenReturn(order);
        doThrow(new IllegalStateException("rabbit down")).when(orderEventPublisher).publishOrderCreated(order);

        assertThrows(ServiceException.class, () -> orderService.createOrder(request));
    }
}
