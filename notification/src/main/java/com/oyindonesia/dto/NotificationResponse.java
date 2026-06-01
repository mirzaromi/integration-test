package com.oyindonesia.dto;

import com.oyindonesia.model.Notification;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {

    private Long id;
    private Long orderId;
    private String message;
    private String channel;
    private Instant createdAt;

    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getOrderId(),
                notification.getMessage(),
                notification.getChannel(),
                notification.getCreatedAt()
        );
    }
}
