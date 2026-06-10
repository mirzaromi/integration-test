package com.oyindonesia.support.scenario;

public class ScenarioDefinition {

    private String description;
    private String type; // "http" or "event"
    private RequestDefinition request;
    private PublishDefinition publish;
    private AssertionsDefinition assertions;

    public String getDescription() { return description; }
    public String getType() { return type; }
    public RequestDefinition getRequest() { return request; }
    public PublishDefinition getPublish() { return publish; }
    public AssertionsDefinition getAssertions() { return assertions; }

    @Override
    public String toString() { return description; }
}
