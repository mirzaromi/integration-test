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
 * Applying {@code @ScenarioTest} to a test method is equivalent to:
 * <pre>
 *   &#64;ParameterizedTest(name = "[{index}] {0}")
 *   &#64;ArgumentsSource(ScenarioArgumentsProvider.class)
 * </pre>
 *
 * Each JSON file found in the {@code scenarios/} classpath directory becomes
 * a separate test case in the JUnit report, named by the scenario's "description" field.
 *
 * Usage:
 * <pre>
 *   &#64;ScenarioTest
 *   void run(ScenarioDefinition scenario) throws Exception {
 *       new HttpScenarioExecutor(getBaseUrl()).execute(scenario);
 *   }
 * </pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ParameterizedTest(name = "[{index}] {0}")
@ArgumentsSource(ScenarioArgumentsProvider.class)
public @interface ScenarioTest {
}
