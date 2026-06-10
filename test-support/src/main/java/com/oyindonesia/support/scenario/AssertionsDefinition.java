package com.oyindonesia.support.scenario;

public class AssertionsDefinition {

    private HttpAssertionDefinition http;
    private DatabaseAssertionDefinition database;
    private RabbitMqAssertionDefinition rabbitmq;

    public HttpAssertionDefinition getHttp() { return http; }
    public DatabaseAssertionDefinition getDatabase() { return database; }
    public RabbitMqAssertionDefinition getRabbitmq() { return rabbitmq; }
}
