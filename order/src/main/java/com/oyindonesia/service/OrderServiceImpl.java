package com.oyindonesia.service;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.exception.ServiceException;
import com.oyindonesia.exception.ValidationException;
import com.oyindonesia.model.CreateOrderRequest;
import com.oyindonesia.model.Order;
import com.oyindonesia.messaging.OrderEventPublisher;
import com.oyindonesia.repository.OrderRepository;
import com.oyindonesia.validation.RequestValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.List;

@Singleton
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    private final OrderRepository orderRepository;
    private final RequestValidator requestValidator;
    private final OrderEventPublisher orderEventPublisher;

    @Inject
    public OrderServiceImpl(
            OrderRepository orderRepository,
            RequestValidator requestValidator,
            OrderEventPublisher orderEventPublisher
    ) {
        this.orderRepository = orderRepository;
        this.requestValidator = requestValidator;
        this.orderEventPublisher = orderEventPublisher;
    }

    @Override
    public Order createOrder(CreateOrderRequest request) {
        log.debug("Validating create order request");

        List<String> validationErrors = requestValidator.validate(request);
        if (!validationErrors.isEmpty()) {
            log.warn("Order validation errors: {}", validationErrors);
            throw new ValidationException(validationErrors);
        }

        try {
            log.debug("Persisting order to database");
            Order order = orderRepository.create(
                    request.getCustomerName().trim(),
                    request.getItem().trim(),
                    request.getQuantity()
            );
            log.info("Order persisted with id={}", order.getId());

            try {
                orderEventPublisher.publishOrderCreated(order);
            } catch (Exception e) {
                log.error("Order saved but failed to publish AMQP event for orderId={}", order.getId(), e);
                throw new ServiceException("order created but failed to publish event", e);
            }

            return order;
        } catch (SQLException e) {
            log.error("Database error while creating order", e);
            throw new ServiceException("failed to create order", e);
        }
    }
}
