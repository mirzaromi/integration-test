package com.oyindonesia.support;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ArgumentsSource;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Meta-annotation for scenario-driven integration tests.
 *
 * <p>The {@link #value()} path may define:</p>
 * <ul>
 *   <li>One scenario/test case: {@code { "description": "...", "steps": [...] }}</li>
 *   <li>Many scenarios/test cases: {@code { "scenarios": [ {...}, {...} ] }}</li>
 *   <li>Many scenarios/test cases: {@code [ {...}, {...} ]}</li>
 * </ul>
 *
 * <p>Within a single scenario, {@code steps[]} are executed in order as one flow.
 * Multiple scenarios in the same file become separate parameterized test cases in
 * the report.</p>
 *
 * Usage:
 * <pre>
 *   &#64;ScenarioTest("scenarios/OrderServiceImplIT/order_scenarios.json")
 *   void run(ScenarioDefinition scenario) throws Exception {
 *       new ScenarioExecutor(getBaseUrl()).execute(scenario);
 *   }
 * </pre>
 *
 * The path must be a classpath-relative resource (e.g. resolvable via
 * {@link ClassLoader#getResourceAsStream(String)}).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ParameterizedTest(name = "[{index}] {0}")
@ArgumentsSource(ScenarioArgumentsProvider.class)
public @interface ScenarioTest {

    /**
     * Classpath-relative path to the scenario JSON file this test method should run.
     * Example: {@code "scenarios/OrderServiceImplIT/create_order_happy_path.json"}
     */
    String value();
}
