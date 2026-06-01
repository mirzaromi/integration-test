package com.oyindonesia.messaging;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.DeliverCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

@Singleton
public class OrderCreatedConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderCreatedConsumer.class);

    private final OrderCreatedMessageProcessor messageProcessor;
    private final Connection connection;
    private final Channel channel;

    @Inject
    public OrderCreatedConsumer(OrderCreatedMessageProcessor messageProcessor, RabbitMqSettings settings) {
        this.messageProcessor = messageProcessor;

        try {
            ConnectionFactory factory = settings.createConnectionFactory();
            this.connection = factory.newConnection();
            this.channel = connection.createChannel();

            channel.exchangeDeclare(RabbitMqConfig.ORDER_EXCHANGE, BuiltinExchangeType.DIRECT, true);
            channel.queueDeclare(RabbitMqConfig.ORDER_CREATED_QUEUE, true, false, false, null);
            channel.queueBind(
                    RabbitMqConfig.ORDER_CREATED_QUEUE,
                    RabbitMqConfig.ORDER_EXCHANGE,
                    RabbitMqConfig.ORDER_CREATED_ROUTING_KEY
            );

            log.info("RabbitMQ consumer connected to {}:{}", settings.host(), settings.port());
        } catch (IOException | TimeoutException e) {
            throw new IllegalStateException("Failed to connect RabbitMQ consumer", e);
        }
    }

    public void start() throws IOException {
        DeliverCallback deliverCallback = (consumerTag, delivery) -> {
            String body = new String(delivery.getBody(), StandardCharsets.UTF_8);
            long deliveryTag = delivery.getEnvelope().getDeliveryTag();

            try {
                messageProcessor.process(body);
                channel.basicAck(deliveryTag, false);
            } catch (Exception e) {
                log.error("Failed to process order.created message: {}", body, e);
                channel.basicNack(deliveryTag, false, true);
            }
        };

        channel.basicConsume(RabbitMqConfig.ORDER_CREATED_QUEUE, false, deliverCallback, consumerTag -> {
        });
        log.info("Listening on queue {}", RabbitMqConfig.ORDER_CREATED_QUEUE);
    }

    public void close() {
        try {
            if (channel != null && channel.isOpen()) {
                channel.close();
            }
            if (connection != null && connection.isOpen()) {
                connection.close();
            }
            log.info("RabbitMQ consumer connection closed");
        } catch (IOException | TimeoutException e) {
            log.warn("Error closing RabbitMQ consumer connection", e);
        }
    }
}
