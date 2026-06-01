package com.oyindonesia.service;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.exception.ServiceException;
import com.oyindonesia.exception.ValidationException;
import com.oyindonesia.messaging.OrderCreatedEvent;
import com.oyindonesia.model.CreateNotificationRequest;
import com.oyindonesia.model.Notification;
import com.oyindonesia.repository.NotificationRepository;
import com.oyindonesia.validation.RequestValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.List;

@Singleton
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationRepository notificationRepository;
    private final RequestValidator requestValidator;

    @Inject
    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            RequestValidator requestValidator
    ) {
        this.notificationRepository = notificationRepository;
        this.requestValidator = requestValidator;
    }

    @Override
    public Notification createNotification(CreateNotificationRequest request) {
        log.debug("Validating create notification request");

        List<String> validationErrors = requestValidator.validate(request);
        if (!validationErrors.isEmpty()) {
            log.warn("Notification validation errors: {}", validationErrors);
            throw new ValidationException(validationErrors);
        }

        try {
            log.debug("Persisting notification to database");
            Notification notification = notificationRepository.create(
                    request.getOrderId(),
                    request.getMessage().trim(),
                    request.getChannel().trim()
            );
            log.info("Notification persisted with id={}", notification.getId());
            return notification;
        } catch (SQLException e) {
            log.error("Database error while creating notification", e);
            throw new ServiceException("failed to create notification", e);
        }
    }

    @Override
    public Notification createFromOrderEvent(OrderCreatedEvent event) {
        String message = String.format(
                "Order %d placed: %s ordered %d x %s",
                event.getOrderId(),
                event.getCustomerName(),
                event.getQuantity(),
                event.getItem()
        );

        try {
            log.debug("Creating notification from AMQP event for orderId={}", event.getOrderId());
            Notification notification = notificationRepository.create(
                    event.getOrderId(),
                    message,
                    "amqp"
            );
            log.info("Notification from AMQP persisted with id={} for orderId={}",
                    notification.getId(), event.getOrderId());
            return notification;
        } catch (SQLException e) {
            log.error("Database error while creating notification from AMQP event", e);
            throw new ServiceException("failed to create notification from order event", e);
        }
    }
}
