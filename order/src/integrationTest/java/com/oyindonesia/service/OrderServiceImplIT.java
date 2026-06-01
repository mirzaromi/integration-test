package com.oyindonesia.service;

import com.google.gson.Gson;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.oyindonesia.config.GsonFactory;
import com.oyindonesia.db.Database;
import com.oyindonesia.di.AppModule;
import com.oyindonesia.messaging.OrderCreatedEvent;
import com.oyindonesia.messaging.RabbitMqConfig;
import com.oyindonesia.messaging.RabbitMqOrderEventPublisher;
import com.oyindonesia.messaging.RabbitMqSettings;
import com.oyindonesia.model.CreateOrderRequest;
import com.oyindonesia.model.Order;
import com.oyindonesia.support.IntegrationTestEnvironment;
import com.oyindonesia.support.PostgresTestContainerSupport;
import com.oyindonesia.support.RabbitMqTestContainerSupport;
import com.oyindonesia.support.RabbitMqTestTopology;
import com.oyindonesia.support.TestFixtures;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.GetResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Testcontainers(disabledWithoutDocker = true)
class OrderServiceImplIT {

    @Container
    static PostgreSQLContainer<?> postgres = PostgresTestContainerSupport.create();

    @Container
    static RabbitMQContainer rabbit = RabbitMqTestContainerSupport.create();

    private static final Gson GSON = GsonFactory.create();

    private static Injector injector;

    @BeforeAll
    static void beforeAll() throws Exception {
        String orderDbUrl = PostgresTestContainerSupport.createModuleDatabase(postgres, "order_db");
        IntegrationTestEnvironment.applyDatabase(postgres, orderDbUrl);
        IntegrationTestEnvironment.applyRabbitMq(rabbit);

        Database.migrate();

        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            RabbitMqTestTopology.declare(channel);
        }

        injector = Guice.createInjector(new AppModule());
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
        if (injector != null) {
            injector.getInstance(RabbitMqOrderEventPublisher.class).close();
        }
        IntegrationTestEnvironment.clear();
    }

    @Test
    void createOrder_persistsToDatabaseAndPublishesToQueue() throws Exception {
        CreateOrderRequest request = TestFixtures.validCreateOrderRequest();
        OrderService orderService = injector.getInstance(OrderService.class);

        Order order = orderService.createOrder(request);

        assertNotNull(order.getId());

        try (java.sql.Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT customer_name, item, quantity FROM orders WHERE id = ?")) {
            statement.setLong(1, order.getId());
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                assertEquals("Alice", resultSet.getString("customer_name"));
                assertEquals("Coffee", resultSet.getString("item"));
                assertEquals(2, resultSet.getInt("quantity"));
            }
        }

        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            GetResponse response = channel.basicGet(RabbitMqConfig.ORDER_CREATED_QUEUE, true);
            assertNotNull(response, "expected message on queue " + RabbitMqConfig.ORDER_CREATED_QUEUE);

            OrderCreatedEvent event = GSON.fromJson(
                    new String(response.getBody(), StandardCharsets.UTF_8),
                    OrderCreatedEvent.class
            );
            assertEquals(order.getId(), event.getOrderId());
            assertEquals("Alice", event.getCustomerName());
            assertEquals("Coffee", event.getItem());
            assertEquals(2, event.getQuantity());
        }
    }
}
