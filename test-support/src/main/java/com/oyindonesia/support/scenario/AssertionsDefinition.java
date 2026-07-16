package com.oyindonesia.support.scenario;

public class AssertionsDefinition {

    private HttpAssertionDefinition http;
    private DatabaseAssertionDefinition database;
    private RabbitMqAssertionDefinition rabbitmq;
    private RedisAssertionDefinition redis;

    public HttpAssertionDefinition getHttp() { return http; }
    public DatabaseAssertionDefinition getDatabase() { return database; }
    public RabbitMqAssertionDefinition getRabbitmq() { return rabbitmq; }
    public RedisAssertionDefinition getRedis() { return redis; }
}
