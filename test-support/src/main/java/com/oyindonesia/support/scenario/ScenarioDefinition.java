package com.oyindonesia.support.scenario;

import java.util.List;

public class ScenarioDefinition {

    private String description;
    private List<StepDefinition> steps;

    public String getDescription() { return description; }
    public List<StepDefinition> getSteps() { return steps; }

    @Override
    public String toString() {
        return description != null && !description.isBlank() ? description : "Unnamed scenario";
    }
}
