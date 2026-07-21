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
    void setupMock() {
        Mockito.reset(repositorySpy);
        try {
            Mockito.doThrow(new SQLException("Database is down"))
                    .when(repositorySpy)
                    .findById(999L);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        jedis.flushAll();
    }

    @ScenarioTest("scenarios/OrderCacheIT/01_cache_miss_and_populate.json")
    void runCacheMiss(ScenarioDefinition scenario) throws Exception {
        new com.oyindonesia.support.ScenarioExecutor(getBaseUrl()).execute(scenario);
    }

    @ScenarioTest("scenarios/OrderCacheIT/02_cache_hit_db_bypassed.json")
    void runCacheHit(ScenarioDefinition scenario) throws Exception {
        new com.oyindonesia.support.ScenarioExecutor(getBaseUrl()).execute(scenario);
    }
}
