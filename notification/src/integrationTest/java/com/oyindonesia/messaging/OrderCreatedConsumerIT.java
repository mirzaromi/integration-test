package com.oyindonesia.messaging;

import com.google.gson.Gson;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.oyindonesia.config.GsonFactory;
import com.oyindonesia.db.Database;
import com.oyindonesia.di.AppModule;
import com.oyindonesia.support.BaseIntegrationTest;
import com.oyindonesia.support.RabbitMqTestTopology;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.MessageProperties;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderCreatedConsumerIT extends BaseIntegrationTest {

    private static final Gson GSON = GsonFactory.create();

    private static Injector injector;
    private static OrderCreatedConsumer consumer;

    @BeforeAll
    static void beforeAll() throws Exception {
        initializeEnvironment("notification_db");

        Database.migrate();

        injector = Guice.createInjector(new AppModule());
        consumer = injector.getInstance(OrderCreatedConsumer.class);
        consumer.start();
    }

    @BeforeEach
    void purgeQueue() throws Exception {
        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            RabbitMqTestTopology.purgeQueue(channel);
        }
    }

    @AfterAll
    static void afterAll() {
        if (consumer != null) {
            consumer.close();
        }
    }

    @Test
    void processMessageFromQueue_persistsNotification() throws Exception {
        long orderId = 99L;
        OrderCreatedEvent event = new OrderCreatedEvent(orderId, "Bob", "Tea", 1);
        byte[] payload = GSON.toJson(event).getBytes(StandardCharsets.UTF_8);
        String expectedMessage = "Order 99 placed: Bob ordered 1 x Tea";

        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            RabbitMqTestTopology.declare(channel);
            channel.basicPublish(
                    RabbitMqConfig.ORDER_EXCHANGE,
                    RabbitMqConfig.ORDER_CREATED_ROUTING_KEY,
                    MessageProperties.PERSISTENT_TEXT_PLAIN,
                    payload
            );
        }

        Awaitility.await()
                .atMost(Duration.ofSeconds(15))
                .untilAsserted(() -> assertNotificationExists(orderId, expectedMessage));
    }

    private static void assertNotificationExists(long orderId, String expectedMessage) throws Exception {
        try (java.sql.Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT message, channel FROM notifications WHERE order_id = ?")) {
            statement.setLong(1, orderId);
            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next(), "expected notification row for order " + orderId);
                assertEquals(expectedMessage, resultSet.getString("message"));
                assertEquals("amqp", resultSet.getString("channel"));
            }
        }
    }
}
