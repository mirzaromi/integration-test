package com.oyindonesia.messaging;

import com.google.gson.Gson;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Singleton
public class OrderCreatedMessageProcessor {

    private static final Logger log = LoggerFactory.getLogger(OrderCreatedMessageProcessor.class);

    private final Gson gson;
    private final NotificationService notificationService;

    @Inject
    public OrderCreatedMessageProcessor(Gson gson, NotificationService notificationService) {
        this.gson = gson;
        this.notificationService = notificationService;
    }

    public void process(String body) {
        log.info("Received order.created message: {}", body);
        OrderCreatedEvent event = gson.fromJson(body, OrderCreatedEvent.class);
        notificationService.createFromOrderEvent(event);
        log.info("Processed order.created for orderId={}", event.getOrderId());
    }
}
