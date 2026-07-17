package com.oyindonesia.support.scenario;

public class SeedDefinition {
    private DatabaseSeedDefinition database;
    private RedisSeedDefinition redis;
    private RabbitMqSeedDefinition rabbitmq;

    public DatabaseSeedDefinition getDatabase() {
        return database;
    }

    public RedisSeedDefinition getRedis() {
        return redis;
    }

    public RabbitMqSeedDefinition getRabbitmq() {
        return rabbitmq;
    }
}
