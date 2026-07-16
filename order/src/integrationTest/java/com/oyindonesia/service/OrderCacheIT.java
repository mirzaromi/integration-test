package com.oyindonesia.service;

import com.google.gson.Gson;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.util.Modules;
import com.oyindonesia.controller.HealthController;
import com.oyindonesia.controller.OrderController;
import com.oyindonesia.db.Database;
import com.oyindonesia.di.AppModule;
import com.oyindonesia.messaging.RabbitMqOrderEventPublisher;
import com.oyindonesia.messaging.RabbitMqSettings;
import com.oyindonesia.model.Order;
import com.oyindonesia.repository.JdbcOrderRepository;
import com.oyindonesia.repository.OrderRepository;
import com.oyindonesia.support.BaseHttpIntegrationTest;
import com.oyindonesia.support.HttpScenarioExecutor;
import com.oyindonesia.support.RabbitMqTestTopology;
import com.oyindonesia.support.ScenarioTest;
import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.oyindonesia.web.SparkWebConfigurer;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mockito;
import redis.clients.jedis.JedisPooled;

import java.sql.SQLException;

class OrderCacheIT extends BaseHttpIntegrationTest {

    private static OrderRepository repositorySpy;
    private JedisPooled jedis;
    private Gson gson;

    @Override
    protected void beforeServerStart() throws Exception {
        initializeEnvironment("order_db");
        Database.migrate();

        try (Connection connection = new RabbitMqSettings().createConnectionFactory().newConnection();
             Channel channel = connection.createChannel()) {
            RabbitMqTestTopology.declare(channel);
        }
    }

    @Override
    protected Injector createInjector() {
        repositorySpy = Mockito.spy(new JdbcOrderRepository());
        return Guice.createInjector(Modules.override(new AppModule()).with(new AbstractModule() {
            @Override
            protected void configure() {
                bind(OrderRepository.class).toInstance(repositorySpy);
            }
        }));
    }

    @Override
    protected void registerRoutes(Injector injector) {
        injector.getInstance(SparkWebConfigurer.class).configure("order");
        injector.getInstance(HealthController.class).registerRoutes();
        injector.getInstance(OrderController.class).registerRoutes();

        jedis = injector.getInstance(JedisPooled.class);
        gson = injector.getInstance(Gson.class);
    }

    @Override
    protected void onServerStop(Injector injector) {
        injector.getInstance(RabbitMqOrderEventPublisher.class).close();
    }

    @BeforeEach
    void setupCache() {
        Mockito.reset(repositorySpy);
        try {
            Mockito.doThrow(new SQLException("Database is down"))
                    .when(repositorySpy)
                    .findById(999L);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        jedis.flushAll();

        // Pre-populate for cache hit scenario
        Order cachedOrder = new Order(999L, "Charlie", "Latte", 1, java.time.Instant.now());
        jedis.set("order:999", gson.toJson(cachedOrder));
    }

    @ScenarioTest
    void run(ScenarioDefinition scenario) throws Exception {
        new HttpScenarioExecutor(getBaseUrl()).execute(scenario);
    }
}
