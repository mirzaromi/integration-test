package com.oyindonesia;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.oyindonesia.controller.HealthController;
import com.oyindonesia.controller.OrderController;
import com.oyindonesia.db.Database;
import com.oyindonesia.di.AppModule;
import com.oyindonesia.messaging.RabbitMqOrderEventPublisher;
import com.oyindonesia.web.SparkWebConfigurer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static spark.Spark.port;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        log.info("Starting order service");

        Database.migrate();

        Injector injector = Guice.createInjector(new AppModule());

        RabbitMqOrderEventPublisher eventPublisher = injector.getInstance(RabbitMqOrderEventPublisher.class);
        Runtime.getRuntime().addShutdownHook(new Thread(eventPublisher::close));

        int servicePort = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        port(servicePort);

        injector.getInstance(SparkWebConfigurer.class).configure("order");
        injector.getInstance(HealthController.class).registerRoutes();
        injector.getInstance(OrderController.class).registerRoutes();

        log.info("Order service listening on port {}", servicePort);
    }
}
