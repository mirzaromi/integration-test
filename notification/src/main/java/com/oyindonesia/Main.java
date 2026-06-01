package com.oyindonesia;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.oyindonesia.controller.HealthController;
import com.oyindonesia.controller.NotificationController;
import com.oyindonesia.db.Database;
import com.oyindonesia.di.AppModule;
import com.oyindonesia.messaging.OrderCreatedConsumer;
import com.oyindonesia.web.SparkWebConfigurer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

import static spark.Spark.port;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        log.info("Starting notification service");

        Database.migrate();

        Injector injector = Guice.createInjector(new AppModule());

        OrderCreatedConsumer orderCreatedConsumer = injector.getInstance(OrderCreatedConsumer.class);
        try {
            orderCreatedConsumer.start();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to start RabbitMQ consumer", e);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(orderCreatedConsumer::close));

        int servicePort = Integer.parseInt(System.getenv().getOrDefault("PORT", "8081"));
        port(servicePort);

        injector.getInstance(SparkWebConfigurer.class).configure("notification");
        injector.getInstance(HealthController.class).registerRoutes();
        injector.getInstance(NotificationController.class).registerRoutes();

        log.info("Notification service listening on port {}", servicePort);
    }
}
