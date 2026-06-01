package com.oyindonesia.messaging;

import com.google.gson.Gson;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.model.Order;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.MessageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

@Singleton
public class RabbitMqOrderEventPublisher implements OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitMqOrderEventPublisher.class);

    private final Gson gson;
    private final Connection connection;
    private final Channel channel;

    @Inject
    public RabbitMqOrderEventPublisher(Gson gson, RabbitMqSettings settings) {
        this.gson = gson;
        try {
            ConnectionFactory factory = settings.createConnectionFactory();
            this.connection = factory.newConnection();
            this.channel = connection.createChannel();
            channel.exchangeDeclare(RabbitMqConfig.ORDER_EXCHANGE, BuiltinExchangeType.DIRECT, true);
            log.info("RabbitMQ publisher connected to {}:{}", settings.host(), settings.port());
        } catch (IOException | TimeoutException e) {
            throw new IllegalStateException("Failed to connect RabbitMQ publisher", e);
        }
    }

    @Override
    public void publishOrderCreated(Order order) {
        OrderCreatedEvent event = OrderEventPayloads.toEvent(order);
        byte[] payload = OrderEventPayloads.toJsonBytes(gson, event);
        try {
            channel.basicPublish(
                    RabbitMqConfig.ORDER_EXCHANGE,
                    RabbitMqConfig.ORDER_CREATED_ROUTING_KEY,
                    MessageProperties.PERSISTENT_TEXT_PLAIN,
                    payload
            );
            log.info("Published order.created event for orderId={}", order.getId());
        } catch (IOException e) {
            log.error("Failed to publish order.created event for orderId={}", order.getId(), e);
            throw new IllegalStateException("failed to publish order event", e);
        }
    }

    public void close() {
        try {
            if (channel != null && channel.isOpen()) {
                channel.close();
            }
            if (connection != null && connection.isOpen()) {
                connection.close();
            }
            log.info("RabbitMQ publisher connection closed");
        } catch (IOException | TimeoutException e) {
            log.warn("Error closing RabbitMQ publisher connection", e);
        }
    }
}
