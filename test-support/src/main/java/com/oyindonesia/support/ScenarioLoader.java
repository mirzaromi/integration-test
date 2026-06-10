package com.oyindonesia.support;

import com.google.gson.Gson;
import com.oyindonesia.support.scenario.ScenarioDefinition;

import java.io.InputStream;
import java.io.InputStreamReader;

public final class ScenarioLoader {

    private static final Gson GSON = new Gson();

    private ScenarioLoader() {
    }

    /**
     * Loads a scenario JSON file from the test classpath.
     *
     * @param classpathResource e.g. "scenarios/create_order_happy_path.json"
     * @return the parsed ScenarioDefinition
     */
    public static ScenarioDefinition load(String classpathResource) {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try (InputStream is = cl.getResourceAsStream(classpathResource)) {
            if (is == null) {
                throw new IllegalArgumentException(
                        "Scenario file not found on classpath: " + classpathResource);
            }
            return GSON.fromJson(new InputStreamReader(is), ScenarioDefinition.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load scenario: " + classpathResource, e);
        }
    }
}
