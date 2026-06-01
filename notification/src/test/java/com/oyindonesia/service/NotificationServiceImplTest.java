package com.oyindonesia.service;

import com.oyindonesia.exception.ServiceException;
import com.oyindonesia.exception.ValidationException;
import com.oyindonesia.messaging.OrderCreatedEvent;
import com.oyindonesia.model.Notification;
import com.oyindonesia.repository.NotificationRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private RequestValidator requestValidator;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    @Test
    void createNotification_success() throws SQLException {
        var request = TestFixtures.validCreateNotificationRequest();
        var notification = new Notification(1L, 1L, "Your order has been placed", "email", Instant.now());

        when(requestValidator.validate(any())).thenReturn(List.of());
        when(notificationRepository.create(1L, "Your order has been placed", "email")).thenReturn(notification);

        Notification result = notificationService.createNotification(request);

        assertEquals(1L, result.getId());
    }

    @Test
    void createNotification_validationFails() {
        var request = TestFixtures.validCreateNotificationRequest();
        when(requestValidator.validate(any())).thenReturn(List.of("message must not be blank"));

        assertThrows(ValidationException.class, () -> notificationService.createNotification(request));
    }

    @Test
    void createFromOrderEvent_success() throws SQLException {
        var event = new OrderCreatedEvent(5L, "Alice", "Coffee", 2);
        String expectedMessage = "Order 5 placed: Alice ordered 2 x Coffee";
        var notification = new Notification(10L, 5L, expectedMessage, "amqp", Instant.now());

        when(notificationRepository.create(5L, expectedMessage, "amqp")).thenReturn(notification);

        Notification result = notificationService.createFromOrderEvent(event);

        assertEquals(10L, result.getId());
        assertEquals(expectedMessage, result.getMessage());
        verify(notificationRepository).create(5L, expectedMessage, "amqp");
    }

    @Test
    void createFromOrderEvent_databaseFails() throws SQLException {
        var event = new OrderCreatedEvent(1L, "Alice", "Coffee", 1);
        when(notificationRepository.create(any(), any(), eq("amqp")))
                .thenThrow(new SQLException("db down"));

        assertThrows(ServiceException.class, () -> notificationService.createFromOrderEvent(event));
    }
}
