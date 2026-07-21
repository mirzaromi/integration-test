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
 * Each IT class must declare exactly <em>one</em> scenario file via {@link #value()}.
 * That file may contain multiple named steps — but the binding between test class
 * and scenario file is explicit and visible in source code.
 *
 * Usage:
 * <pre>
 *   &#64;ScenarioTest("scenarios/OrderServiceImplIT/create_order_happy_path.json")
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
