package com.oyindonesia.support;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.oyindonesia.support.scenario.StepDefinition;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads scenario JSON off the test classpath.
 *
 * <p>Steps are deserialized through a custom adapter that keeps each step's raw JSON,
 * which is what lets handlers claim their own sections without the loader knowing
 * every backend.</p>
 *
 * <p>Files are structurally validated on load. A malformed scenario fails immediately
 * with a message naming the file and the step, rather than surfacing later as a
 * NullPointerException from somewhere inside the executor.</p>
 */
public final class ScenarioLoader {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(StepDefinition.class, stepDeserializer())
            .create();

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
        return scenarios.get(0);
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
            if (!root.isJsonObject()) {
                throw new IllegalArgumentException(
                        "Scenario file must contain an object or an array: " + classpathResource);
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

    /**
     * Keeps each step's raw JSON alongside its name and type, so handlers can read the
     * sections they own.
     */
    private static JsonDeserializer<StepDefinition> stepDeserializer() {
        return (json, typeOfT, context) -> {
            if (!json.isJsonObject()) {
                throw new IllegalArgumentException("Each entry of 'steps' must be an object but was " + json);
            }
            JsonObject object = json.getAsJsonObject();
            return StepDefinition.of(
                    asString(object, "name"),
                    asString(object, "type"),
                    object);
        };
    }

    private static String asString(JsonObject object, String member) {
        if (!object.has(member) || object.get(member).isJsonNull()) {
            return null;
        }
        return object.get(member).getAsString();
    }

    private static void validateScenario(String classpathResource, ScenarioDefinition scenario, int index) {
        String where = "Scenario #" + index + " in " + classpathResource;

        if (scenario.getSteps() == null || scenario.getSteps().isEmpty()) {
            throw new IllegalArgumentException(where + " must define at least one step");
        }

        List<StepDefinition> steps = scenario.getSteps();
        for (int i = 0; i < steps.size(); i++) {
            validateStep(where, steps.get(i), i);
        }
    }

    /**
     * Checks the invariants that hold regardless of which handlers are registered.
     * Handler-specific keys are validated by the registry when the step runs, where the
     * set of registered handlers is known.
     */
    private static void validateStep(String where, StepDefinition step, int index) {
        String stepLabel = where + ", step " + index + " ('" + step.describe() + "')";

        if (step.getType() == null || step.getType().isBlank()) {
            throw new IllegalArgumentException(stepLabel + " must declare a 'type'");
        }

        // Surfaces the common mistake of writing the trigger block for the wrong type.
        if ("http".equalsIgnoreCase(step.getType())) {
            JsonObject request = step.section("request");
            if (request == null) {
                throw new IllegalArgumentException(stepLabel + " has type 'http' but no 'request' block");
            }
            requireMember(stepLabel, request, "request", "method");
            requireMember(stepLabel, request, "request", "path");
        } else if ("event".equalsIgnoreCase(step.getType())) {
            JsonObject publish = step.section("publish");
            if (publish == null) {
                throw new IllegalArgumentException(stepLabel + " has type 'event' but no 'publish' block");
            }
            requireMember(stepLabel, publish, "publish", "exchange");
        }

        // Forces the shape that lets handlers be looked up by key, so a mistyped block
        // is reported here rather than being silently skipped at run time.
        step.sections("seed");
        step.sections("assertions");
    }

    private static void requireMember(String stepLabel, JsonObject object, String blockName, String member) {
        if (!object.has(member) || object.get(member).isJsonNull()) {
            throw new IllegalArgumentException(
                    stepLabel + ": '" + blockName + "' requires a '" + member + "'");
        }
    }
}
