package com.oyindonesia.service;

import com.google.gson.Gson;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.oyindonesia.config.GsonFactory;
import com.oyindonesia.controller.HealthController;
import com.oyindonesia.controller.OrderController;
import com.oyindonesia.db.Database;
import com.oyindonesia.di.AppModule;
import com.oyindonesia.dto.OrderResponse;
import com.oyindonesia.messaging.OrderCreatedEvent;
import com.oyindonesia.messaging.RabbitMqConfig;
import com.oyindonesia.messaging.RabbitMqOrderEventPublisher;
import com.oyindonesia.messaging.RabbitMqSettings;
import com.oyindonesia.support.IntegrationTestEnvironment;
import com.oyindonesia.support.PostgresTestContainerSupport;
import com.oyindonesia.support.RabbitMqTestContainerSupport;
import com.oyindonesia.support.RabbitMqTestTopology;
import com.oyindonesia.web.SparkWebConfigurer;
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
import spark.Spark;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
class OrderServiceImplIT {

    @Container
    static PostgreSQLContainer<?> postgres = PostgresTestContainerSupport.create();

    @Container
    static RabbitMQContainer rabbit = RabbitMqTestContainerSupport.create();

    private static final Gson GSON = GsonFactory.create();
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private static Injector injector;
    private static String baseUrl;

    @BeforeAll
    static void beforeAll() throws Exception {
        // Apply container configuration as system properties
        String orderDbUrl = PostgresTestContainerSupport.createModuleDatabase(postgres, "order_db");
        IntegrationTestEnvironment.applyDatabase(postgres, orderDbUrl);
        IntegrationTestEnvironment.applyRabbitMq(rabbit);

        Database.migrate();

        // Pre-declare the RabbitMQ topology (exchange + queue + binding)
        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            RabbitMqTestTopology.declare(channel);
        }

        // Choose a random free port so the test server doesn't collide with anything
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        baseUrl = "http://localhost:" + port;

        // Boot Spark on the chosen port, then register all routes via Guice
        Spark.port(port);
        injector = Guice.createInjector(new AppModule());
        injector.getInstance(SparkWebConfigurer.class).configure("order");
        injector.getInstance(HealthController.class).registerRoutes();
        injector.getInstance(OrderController.class).registerRoutes();

        // Block until Spark / embedded Jetty has finished initialising
        Spark.awaitInitialization();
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
        Spark.stop();
        Spark.awaitStop();
        IntegrationTestEnvironment.clear();
    }

    // -----------------------------------------------------------------------
    // Happy path: POST /orders  →  201 + DB row + RabbitMQ event
    // -----------------------------------------------------------------------

    @Test
    void postOrder_returns201_andPersistsToDatabaseAndPublishesEvent() throws Exception {
        String body = """
                {
                  "customerName": "Alice",
                  "item": "Coffee",
                  "quantity": 2
                }
                """;

        HttpResponse<String> response = postOrders(body);

        // 1. HTTP status
        assertEquals(201, response.statusCode(),
                "Expected 201 Created – body: " + response.body());

        // 2. Response body fields
        OrderResponse orderResponse = GSON.fromJson(response.body(), OrderResponse.class);
        assertNotNull(orderResponse.getId(), "id must be present in the response body");
        assertEquals("Alice", orderResponse.getCustomerName());
        assertEquals("Coffee", orderResponse.getItem());
        assertEquals(2, orderResponse.getQuantity());

        // 3. Database row
        try (java.sql.Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT customer_name, item, quantity FROM orders WHERE id = ?")) {
            ps.setLong(1, orderResponse.getId());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), "Expected a row in `orders` for id=" + orderResponse.getId());
                assertEquals("Alice", rs.getString("customer_name"));
                assertEquals("Coffee", rs.getString("item"));
                assertEquals(2, rs.getInt("quantity"));
            }
        }

        // 4. RabbitMQ event
        try (Connection amqpConn = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = amqpConn.createChannel()) {
            GetResponse amqpMsg = channel.basicGet(RabbitMqConfig.ORDER_CREATED_QUEUE, true);
            assertNotNull(amqpMsg, "Expected a message on queue " + RabbitMqConfig.ORDER_CREATED_QUEUE);

            OrderCreatedEvent event = GSON.fromJson(
                    new String(amqpMsg.getBody(), StandardCharsets.UTF_8),
                    OrderCreatedEvent.class
            );
            assertEquals(orderResponse.getId(), event.getOrderId());
            assertEquals("Alice", event.getCustomerName());
            assertEquals("Coffee", event.getItem());
            assertEquals(2, event.getQuantity());
        }
    }

    // -----------------------------------------------------------------------
    // Validation failure: POST /orders with missing required fields  →  400
    // -----------------------------------------------------------------------

    @Test
    void postOrder_returns400_whenRequiredFieldsAreMissing() throws Exception {
        HttpResponse<String> response = postOrders("{}");

        assertEquals(400, response.statusCode(),
                "Expected 400 Bad Request – body: " + response.body());
    }

    // -----------------------------------------------------------------------
    // Helper
    // -----------------------------------------------------------------------

    private static HttpResponse<String> postOrders(String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/orders"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
