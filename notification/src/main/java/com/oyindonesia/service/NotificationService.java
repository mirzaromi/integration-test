package com.oyindonesia.service;

import com.oyindonesia.messaging.OrderCreatedEvent;
import com.oyindonesia.model.CreateNotificationRequest;
import com.oyindonesia.model.Notification;

public interface NotificationService {

    Notification createNotification(CreateNotificationRequest request);

    Notification createFromOrderEvent(OrderCreatedEvent event);
}
