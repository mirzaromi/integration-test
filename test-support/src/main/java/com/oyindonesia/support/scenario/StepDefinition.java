package com.oyindonesia.support.scenario;

public class StepDefinition {
    private String name;
    private String type; // "http" or "event"
    private SeedDefinition seed;
    private RequestDefinition request;
    private PublishDefinition publish;
    private AssertionsDefinition assertions;

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public SeedDefinition getSeed() {
        return seed;
    }

    public RequestDefinition getRequest() {
        return request;
    }

    public PublishDefinition getPublish() {
        return publish;
    }

    public AssertionsDefinition getAssertions() {
        return assertions;
    }
}
