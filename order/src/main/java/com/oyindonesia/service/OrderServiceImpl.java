package com.oyindonesia.service;

import com.google.gson.Gson;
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
import redis.clients.jedis.JedisPooled;

import java.sql.SQLException;
import java.util.List;

@Singleton
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    private final OrderRepository orderRepository;
    private final RequestValidator requestValidator;
    private final OrderEventPublisher orderEventPublisher;
    private final JedisPooled jedisPooled;
    private final Gson gson;

    @Inject
    public OrderServiceImpl(
            OrderRepository orderRepository,
            RequestValidator requestValidator,
            OrderEventPublisher orderEventPublisher,
            JedisPooled jedisPooled,
            Gson gson
    ) {
        this.orderRepository = orderRepository;
        this.requestValidator = requestValidator;
        this.orderEventPublisher = orderEventPublisher;
        this.jedisPooled = jedisPooled;
        this.gson = gson;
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
                jedisPooled.set("order:" + order.getId(), gson.toJson(order));
            } catch (Exception e) {
                log.warn("Failed to cache newly created order id={}", order.getId(), e);
            }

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

    @Override
    public Order getOrder(long id) {
        try {
            String cachedOrder = jedisPooled.get("order:" + id);
            if (cachedOrder != null) {
                log.info("Cache hit: retrieved order id={} from Redis", id);
                return gson.fromJson(cachedOrder, Order.class);
            }
        } catch (Exception e) {
            log.warn("Failed to retrieve order from Redis cache", e);
        }

        try {
            Order order = orderRepository.findById(id);
            if (order != null) {
                log.info("Cache miss: retrieved order id={} from DB, writing to Redis", id);
                try {
                    jedisPooled.set("order:" + id, gson.toJson(order));
                } catch (Exception e) {
                    log.warn("Failed to write order to Redis cache", e);
                }
            }
            return order;
        } catch (SQLException e) {
            log.error("Database error while retrieving order id={}", id, e);
            throw new ServiceException("failed to retrieve order", e);
        }
    }
}
