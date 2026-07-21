package com.oyindonesia.support;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.oyindonesia.support.scenario.ScenarioDefinition;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class ScenarioLoader {

    private static final Gson GSON = new Gson();

    private ScenarioLoader() {
    }

    /**
     * Loads a scenario JSON file from the test classpath.
     *
     * <p>Supports three shapes:</p>
     * <ul>
     *   <li>Single scenario: {@code { "description": "...", "steps": [...] }}</li>
     *   <li>Scenario suite: {@code { "scenarios": [ {...}, {...} ] }}</li>
     *   <li>Scenario array: {@code [ {...}, {...} ]}</li>
     * </ul>
     *
     * @param classpathResource e.g. "scenarios/create_order_happy_path.json"
     * @return the parsed ScenarioDefinition
     * @throws IllegalArgumentException if the file defines more than one scenario
     */
    public static ScenarioDefinition load(String classpathResource) {
        List<ScenarioDefinition> scenarios = loadAll(classpathResource);
        if (scenarios.size() != 1) {
            throw new IllegalArgumentException(
                    "Expected exactly one scenario in " + classpathResource
                            + " but found " + scenarios.size()
                            + ". Use loadAll() or split scenarios across files.");
        }
        return scenarios.getFirst();
    }

    /**
     * Loads every scenario defined in a JSON file from the test classpath.
     *
     * @param classpathResource classpath-relative path to the scenario JSON file
     * @return one entry per scenario/test case in the file
     */
    public static List<ScenarioDefinition> loadAll(String classpathResource) {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try (InputStream is = cl.getResourceAsStream(classpathResource)) {
            if (is == null) {
                throw new IllegalArgumentException(
                        "Scenario file not found on classpath: " + classpathResource);
            }

            JsonElement root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            if (root.isJsonArray()) {
                return deserializeScenarios(classpathResource, root.getAsJsonArray());
            }

            JsonObject object = root.getAsJsonObject();
            if (object.has("scenarios")) {
                JsonElement scenarios = object.get("scenarios");
                if (!scenarios.isJsonArray()) {
                    throw new IllegalArgumentException(
                            "'scenarios' must be an array in " + classpathResource);
                }
                return deserializeScenarios(classpathResource, scenarios.getAsJsonArray());
            }

            ScenarioDefinition scenario = GSON.fromJson(object, ScenarioDefinition.class);
            validateScenario(classpathResource, scenario, 1);
            return List.of(scenario);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to load scenario: " + classpathResource, e);
        }
    }

    private static List<ScenarioDefinition> deserializeScenarios(String classpathResource, JsonArray array) {
        if (array.isEmpty()) {
            throw new IllegalArgumentException("Scenario file contains no scenarios: " + classpathResource);
        }

        List<ScenarioDefinition> scenarios = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++) {
            ScenarioDefinition scenario = GSON.fromJson(array.get(i), ScenarioDefinition.class);
            validateScenario(classpathResource, scenario, i + 1);
            scenarios.add(scenario);
        }
        return scenarios;
    }

    private static void validateScenario(String classpathResource, ScenarioDefinition scenario, int index) {
        if (scenario.getSteps() == null || scenario.getSteps().isEmpty()) {
            throw new IllegalArgumentException(
                    "Scenario #" + index + " in " + classpathResource + " must define at least one step");
        }
    }
}
