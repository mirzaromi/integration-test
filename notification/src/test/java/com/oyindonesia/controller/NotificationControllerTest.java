package com.oyindonesia.controller;

import com.oyindonesia.dto.NotificationResponse;
import com.oyindonesia.exception.ValidationException;
import com.oyindonesia.model.Notification;
import com.oyindonesia.service.NotificationService;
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
class NotificationControllerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private Request request;

    @Mock
    private Response response;

    private NotificationController controller;

    @BeforeEach
    void setUp() {
        controller = new NotificationController(notificationService, TestFixtures.gson());
    }

    @Test
    void createNotification_success_returnsNotificationResponse() {
        when(request.body()).thenReturn("""
                {"orderId":1,"message":"Hello","channel":"email"}
                """);
        var notification = new Notification(1L, 1L, "Hello", "email", Instant.now());
        when(notificationService.createNotification(any())).thenReturn(notification);

        NotificationResponse result = controller.createNotification(request, response);

        assertEquals(1L, result.getId());
        assertEquals("Hello", result.getMessage());
        verify(response).status(201);
    }

    @Test
    void createNotification_validationError_halts400() {
        when(request.body()).thenReturn("""
                {"orderId":1,"message":"Hello","channel":"email"}
                """);
        when(notificationService.createNotification(any()))
                .thenThrow(new ValidationException(List.of("channel must not be blank")));

        HaltException ex = assertThrows(
                HaltException.class,
                () -> controller.createNotification(request, response)
        );

        assertEquals(400, ex.statusCode());
    }
}
