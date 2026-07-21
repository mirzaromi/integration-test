package com.oyindonesia.messaging;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.oyindonesia.db.Database;
import com.oyindonesia.di.AppModule;
import com.oyindonesia.support.BaseIntegrationTest;

import com.oyindonesia.support.RabbitMqTestTopology;
import com.oyindonesia.support.ScenarioTest;
import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

class OrderCreatedConsumerIT extends BaseIntegrationTest {

    private Injector injector;
    private OrderCreatedConsumer consumer;

    // -----------------------------------------------------------------------
    // Lifecycle
    // -----------------------------------------------------------------------

    @BeforeAll
    void setUp() throws Exception {
        initializeEnvironment("notification_db");
        Database.migrate();

        injector = Guice.createInjector(new AppModule());
        consumer = injector.getInstance(OrderCreatedConsumer.class);
        consumer.start();
    }

    @BeforeEach
    void purgeNotificationQueue() throws Exception {
        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            RabbitMqTestTopology.purgeQueue(channel);
        }
    }

    @AfterAll
    void tearDown() {
        if (consumer != null) {
            consumer.close();
        }
    }

    // -----------------------------------------------------------------------
    // Scenario-driven tests — each JSON file = 1 test case in the report
    // -----------------------------------------------------------------------

    @ScenarioTest("scenarios/order_event_persists_notification.json")
    void runOrderEventPersistsNotification(ScenarioDefinition scenario) throws Exception {
        new com.oyindonesia.support.ScenarioExecutor(null).execute(scenario);
    }
}
