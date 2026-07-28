package com.oyindonesia.support;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.oyindonesia.support.engine.AssertionHandler;
import com.oyindonesia.support.engine.Await;
import com.oyindonesia.support.engine.AwaitSettings;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.engine.HandlerRegistry;
import com.oyindonesia.support.env.ConnectionRegistry;
import com.oyindonesia.support.env.ScenarioEnvironment;
import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.oyindonesia.support.scenario.StepDefinition;

import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;

/**
 * Runs a scenario: for each step, seed state, perform the trigger, then assert.
 *
 * <p>The executor deliberately knows nothing about Postgres, Redis or RabbitMQ. It
 * looks each section of a step up in a {@link HandlerRegistry} and delegates, so
 * supporting a new backend means registering a handler rather than editing this
 * class:</p>
 *
 * <pre>
 *   HandlerRegistry registry = HandlerRegistry.withDefaults()
 *           .registerAssertion(new KafkaAssertionHandler());
 *   new ScenarioExecutor(environment, registry).execute(scenario);
 * </pre>
 *
 * <p>Assertions that observe asynchronous side effects are retried within a budget —
 * see {@link AwaitSettings} — so a consumer that takes a moment to catch up does not
 * make the suite flaky.</p>
 */
public class ScenarioExecutor {

    private final ScenarioEnvironment environment;
    private final HandlerRegistry registry;
    private final Gson gson;
    private final HttpClient httpClient;

    /**
     * Runs scenarios that make no HTTP calls — those that publish an event and then
     * assert on what a consumer did with it.
     */
    public ScenarioExecutor() {
        this(ScenarioEnvironment.fromAmbient(null), HandlerRegistry.withDefaults());
    }

    /**
     * Runs scenarios against a service reachable at {@code baseUrl}, taking every other
     * coordinate from the ambient environment. This is the constructor an integration
     * test uses when Testcontainers has published its coordinates as system properties.
     *
     * @param baseUrl base URL of the service under test
     */
    public ScenarioExecutor(String baseUrl) {
        this(ScenarioEnvironment.fromAmbient(baseUrl), HandlerRegistry.withDefaults());
    }

    public ScenarioExecutor(ScenarioEnvironment environment) {
        this(environment, HandlerRegistry.withDefaults());
    }

    public ScenarioExecutor(ScenarioEnvironment environment, HandlerRegistry registry) {
        this.environment = environment;
        this.registry = registry;
        this.gson = new Gson();
        this.httpClient = HttpClient.newHttpClient();
    }

    public void execute(ScenarioDefinition scenario) throws Exception {
        List<StepDefinition> steps = scenario.getSteps();
        if (steps == null || steps.isEmpty()) {
            return;
        }

        ResponseContext responses = new ResponseContext();
        try (ConnectionRegistry connections = new ConnectionRegistry(environment)) {
            ExecutionContext context =
                    new ExecutionContext(environment, connections, responses, gson, httpClient);

            for (int index = 0; index < steps.size(); index++) {
                runStep(scenario, steps.get(index), index, context);
            }
        }
    }

    private void runStep(ScenarioDefinition scenario, StepDefinition step, int index, ExecutionContext context)
            throws Exception {
        try {
            for (Map.Entry<String, JsonObject> seed : step.sections("seed").entrySet()) {
                registry.seedFor(seed.getKey()).seed(seed.getValue(), context);
            }

            registry.triggerFor(step.getType()).trigger(step, index, context);

            for (Map.Entry<String, JsonObject> assertion : step.sections("assertions").entrySet()) {
                verify(registry.assertionFor(assertion.getKey()), assertion.getValue(), context);
            }
        } catch (AssertionError failure) {
            // Preserve the assertion semantics so the report shows a test failure with the
            // real mismatch, rather than an error, while still naming the step that failed.
            AssertionError enriched = new AssertionError(describeFailure(scenario, step, index, failure));
            enriched.setStackTrace(failure.getStackTrace());
            enriched.initCause(failure);
            throw enriched;
        } catch (Exception failure) {
            throw new ScenarioExecutionException(describeFailure(scenario, step, index, failure), failure);
        }
    }

    private void verify(AssertionHandler handler, JsonObject config, ExecutionContext context) throws Exception {
        if (!handler.supportsGenericRetry()) {
            handler.verify(config, context);
            return;
        }
        AwaitSettings await = AwaitSettings.from(config, environment);
        Await.until(await.timeout(), await.pollInterval(), () -> handler.verify(config, context));
    }

    private static String describeFailure(ScenarioDefinition scenario, StepDefinition step,
                                          int index, Throwable failure) {
        String stepName = step.getName() != null ? step.getName() : "step " + index;
        return String.format("Scenario failed: [%s] -> step [%s] -> %s",
                scenario.getDescription(), stepName, failure.getMessage());
    }
}
