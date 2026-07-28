package com.oyindonesia.support.env;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenarioEnvironmentTest {

    @Test
    @DisplayName("an explicitly built environment ignores ambient system properties")
    void explicitEnvironmentIsHermetic() {
        System.setProperty(ScenarioEnvironment.DB_URL, "jdbc:postgresql://ambient/db");
        try {
            ScenarioEnvironment environment = ScenarioEnvironment.builder()
                    .database("jdbc:postgresql://explicit/db", "user", "secret")
                    .build();

            assertEquals("jdbc:postgresql://explicit/db", environment.dbUrl());
        } finally {
            System.clearProperty(ScenarioEnvironment.DB_URL);
        }
    }

    @Test
    @DisplayName("the ambient environment picks up system properties, which is how Testcontainers wires in")
    void ambientEnvironmentReadsSystemProperties() {
        System.setProperty(ScenarioEnvironment.REDIS_HOST, "localhost");
        System.setProperty(ScenarioEnvironment.REDIS_PORT, "6399");
        try {
            ScenarioEnvironment environment = ScenarioEnvironment.fromAmbient(null);

            assertEquals("localhost", environment.redisHost());
            assertEquals(6399, environment.redisPort());
        } finally {
            System.clearProperty(ScenarioEnvironment.REDIS_HOST);
            System.clearProperty(ScenarioEnvironment.REDIS_PORT);
        }
    }

    @Test
    @DisplayName("an explicit base URL wins over the ambient one")
    void explicitBaseUrlTakesPrecedence() {
        System.setProperty(ScenarioEnvironment.BASE_URL, "http://ambient:8080");
        try {
            assertEquals("http://localhost:1234",
                    ScenarioEnvironment.fromAmbient("http://localhost:1234").baseUrl());
        } finally {
            System.clearProperty(ScenarioEnvironment.BASE_URL);
        }
    }

    @Test
    @DisplayName("a missing required value says how to supply it")
    void missingValueExplainsItself() {
        ScenarioEnvironment environment = ScenarioEnvironment.builder().build();

        IllegalStateException thrown = assertThrows(IllegalStateException.class, environment::dbUrl);

        assertTrue(thrown.getMessage().contains(ScenarioEnvironment.DB_URL), thrown.getMessage());
        assertTrue(thrown.getMessage().contains("environment variable"), thrown.getMessage());
    }

    @Test
    @DisplayName("an event-only suite is told what to do when a scenario needs HTTP")
    void missingBaseUrlExplainsItself() {
        ScenarioEnvironment environment = ScenarioEnvironment.builder().build();

        IllegalStateException thrown = assertThrows(IllegalStateException.class, environment::requireBaseUrl);

        assertTrue(thrown.getMessage().contains("base URL"), thrown.getMessage());
    }

    @Test
    @DisplayName("defaults cover the values a local run can reasonably assume")
    void suppliesSensibleDefaults() {
        ScenarioEnvironment environment = ScenarioEnvironment.builder().build();

        assertEquals("app", environment.dbUser());
        assertEquals("/", environment.rabbitVhost());
        assertEquals(5, environment.defaultAwaitSeconds());
        assertEquals(100, environment.pollIntervalMillis());
    }

    @Test
    @DisplayName("the default retry budget is configurable suite-wide")
    void awaitBudgetIsConfigurable() {
        ScenarioEnvironment environment = ScenarioEnvironment.builder().awaitSeconds(30).build();

        assertEquals(30, environment.defaultAwaitSeconds());
    }

    @Test
    @DisplayName("a non-numeric port is reported as a configuration error, not a parse crash")
    void rejectsNonNumericIntegers() {
        ScenarioEnvironment environment = ScenarioEnvironment.builder()
                .set(ScenarioEnvironment.REDIS_PORT, "not-a-port")
                .build();

        IllegalStateException thrown = assertThrows(IllegalStateException.class, environment::redisPort);

        assertTrue(thrown.getMessage().contains("must be an integer"), thrown.getMessage());
    }
}
