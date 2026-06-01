package com.oyindonesia.messaging;

import com.oyindonesia.model.Notification;
import com.oyindonesia.service.NotificationService;
import com.oyindonesia.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderCreatedMessageProcessorTest {

    @Mock
    private NotificationService notificationService;

    @Test
    void process_delegatesToNotificationService() {
        var processor = new OrderCreatedMessageProcessor(TestFixtures.gson(), notificationService);
        String payload = """
                {"orderId":7,"customerName":"Bob","item":"Tea","quantity":1}
                """;
        var notification = new Notification(1L, 7L, "Order 7 placed", "amqp", Instant.now());

        when(notificationService.createFromOrderEvent(org.mockito.ArgumentMatchers.any())).thenReturn(notification);

        processor.process(payload);

        verify(notificationService).createFromOrderEvent(org.mockito.ArgumentMatchers.argThat(event ->
                event.getOrderId() == 7L && "Bob".equals(event.getCustomerName())
        ));
    }
}
