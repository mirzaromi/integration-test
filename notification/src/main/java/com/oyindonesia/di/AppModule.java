package com.oyindonesia.di;

import com.google.gson.Gson;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.oyindonesia.config.GsonFactory;
import com.oyindonesia.controller.HealthController;
import com.oyindonesia.controller.NotificationController;
import com.oyindonesia.web.SparkWebConfigurer;
import com.oyindonesia.repository.JdbcNotificationRepository;
import com.oyindonesia.repository.NotificationRepository;
import com.oyindonesia.service.NotificationService;
import com.oyindonesia.service.NotificationServiceImpl;
import com.oyindonesia.messaging.OrderCreatedConsumer;
import com.oyindonesia.messaging.OrderCreatedMessageProcessor;
import com.oyindonesia.messaging.RabbitMqSettings;
import com.oyindonesia.validation.JakartaRequestValidator;
import com.oyindonesia.validation.RequestValidator;

public class AppModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(RabbitMqSettings.class).in(Singleton.class);
        bind(OrderCreatedMessageProcessor.class).in(Singleton.class);
        bind(OrderCreatedConsumer.class).in(Singleton.class);
        bind(NotificationRepository.class).to(JdbcNotificationRepository.class).in(Singleton.class);
        bind(NotificationService.class).to(NotificationServiceImpl.class).in(Singleton.class);
        bind(RequestValidator.class).to(JakartaRequestValidator.class).in(Singleton.class);
        bind(NotificationController.class).in(Singleton.class);
        bind(HealthController.class).in(Singleton.class);
        bind(SparkWebConfigurer.class).in(Singleton.class);
    }

    @Provides
    @Singleton
    Gson provideGson() {
        return GsonFactory.create();
    }
}
