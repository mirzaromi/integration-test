package com.oyindonesia.service;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.oyindonesia.controller.HealthController;
import com.oyindonesia.controller.OrderController;
import com.oyindonesia.db.Database;
import com.oyindonesia.di.AppModule;
import com.oyindonesia.messaging.RabbitMqOrderEventPublisher;
import com.oyindonesia.messaging.RabbitMqSettings;
import com.oyindonesia.support.BaseHttpIntegrationTest;
import com.oyindonesia.support.RabbitMqTestTopology;

import com.oyindonesia.support.ScenarioTest;
import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.oyindonesia.web.SparkWebConfigurer;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import org.junit.jupiter.api.BeforeEach;

class OrderServiceImplIT extends BaseHttpIntegrationTest {

    // -----------------------------------------------------------------------
    // Template-method hooks
    // -----------------------------------------------------------------------

    @Override
    protected void beforeServerStart() throws Exception {
        initializeEnvironment("order_db");
        Database.migrate();

        // Pre-declare the RabbitMQ topology (exchange + queue + binding)
        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            RabbitMqTestTopology.declare(channel);
        }
    }

    @Override
    protected Injector createInjector() {
        return Guice.createInjector(new AppModule());
    }

    @Override
    protected void registerRoutes(Injector injector) {
        injector.getInstance(SparkWebConfigurer.class).configure("order");
        injector.getInstance(HealthController.class).registerRoutes();
        injector.getInstance(OrderController.class).registerRoutes();
    }

    @Override
    protected void onServerStop(Injector injector) {
        injector.getInstance(RabbitMqOrderEventPublisher.class).close();
    }

    // -----------------------------------------------------------------------
    // Queue cleanup between tests
    // -----------------------------------------------------------------------

    @BeforeEach
    void purgeOrderQueue() throws Exception {
        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            RabbitMqTestTopology.purgeQueue(channel);
        }
    }

    // -----------------------------------------------------------------------
    // Scenario-driven tests — each JSON file = 1 test case in the report
    // -----------------------------------------------------------------------

    @ScenarioTest("scenarios/OrderServiceImplIT/create_order_happy_path.json")
    void runHappyPath(ScenarioDefinition scenario) throws Exception {
        new com.oyindonesia.support.ScenarioExecutor(getBaseUrl()).execute(scenario);
    }

    @ScenarioTest("scenarios/OrderServiceImplIT/create_order_missing_fields.json")
    void runMissingFields(ScenarioDefinition scenario) throws Exception {
        new com.oyindonesia.support.ScenarioExecutor(getBaseUrl()).execute(scenario);
    }

    @ScenarioTest("scenarios/OrderServiceImplIT/create_then_fetch_order.json")
    void runCreateThenFetch(ScenarioDefinition scenario) throws Exception {
        new com.oyindonesia.support.ScenarioExecutor(getBaseUrl()).execute(scenario);
    }

    @ScenarioTest("scenarios/OrderServiceImplIT/rejected_order_writes_nothing.json")
    void runRejectedOrderWritesNothing(ScenarioDefinition scenario) throws Exception {
        new com.oyindonesia.support.ScenarioExecutor(getBaseUrl()).execute(scenario);
    }
}
