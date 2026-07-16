package com.oyindonesia.di;

import com.google.gson.Gson;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.oyindonesia.config.GsonFactory;
import com.oyindonesia.controller.HealthController;
import com.oyindonesia.controller.OrderController;
import com.oyindonesia.web.SparkWebConfigurer;
import com.oyindonesia.repository.JdbcOrderRepository;
import com.oyindonesia.repository.OrderRepository;
import com.oyindonesia.service.OrderService;
import com.oyindonesia.service.OrderServiceImpl;
import com.oyindonesia.messaging.OrderEventPublisher;
import com.oyindonesia.messaging.RabbitMqOrderEventPublisher;
import com.oyindonesia.messaging.RabbitMqSettings;
import com.oyindonesia.validation.JakartaRequestValidator;
import com.oyindonesia.validation.RequestValidator;

import com.oyindonesia.config.RedisSettings;
import redis.clients.jedis.JedisPooled;

public class AppModule extends AbstractModule {

    @Override
    protected void configure() {
        bind(RabbitMqSettings.class).in(Singleton.class);
        bind(RedisSettings.class).in(Singleton.class);
        bind(OrderRepository.class).to(JdbcOrderRepository.class).in(Singleton.class);
        bind(OrderService.class).to(OrderServiceImpl.class).in(Singleton.class);
        bind(OrderEventPublisher.class).to(RabbitMqOrderEventPublisher.class).in(Singleton.class);
        bind(RequestValidator.class).to(JakartaRequestValidator.class).in(Singleton.class);
        bind(OrderController.class).in(Singleton.class);
        bind(HealthController.class).in(Singleton.class);
        bind(SparkWebConfigurer.class).in(Singleton.class);
    }

    @Provides
    @Singleton
    Gson provideGson() {
        return GsonFactory.create();
    }

    @Provides
    @Singleton
    JedisPooled provideJedisPooled(RedisSettings settings) {
        return settings.createJedisPooled();
    }
}
