package com.oyindonesia.support;

import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.oyindonesia.support.scenario.StepDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenarioLoaderTest {

    @Nested
    @DisplayName("file shapes")
    class Shapes {

        @Test
        void loadsASingleScenarioObject() {
            ScenarioDefinition scenario = ScenarioLoader.load("scenarios/single.json");

            assertEquals("single scenario shape", scenario.getDescription());
            assertEquals(1, scenario.getSteps().size());
        }

        @Test
        void loadsAScenariosSuite() {
            List<ScenarioDefinition> scenarios = ScenarioLoader.loadAll("scenarios/suite.json");

            assertEquals(2, scenarios.size());
            assertEquals("first case", scenarios.get(0).getDescription());
            assertEquals("second case", scenarios.get(1).getDescription());
        }

        @Test
        void loadsABareArray() {
            List<ScenarioDefinition> scenarios = ScenarioLoader.loadAll("scenarios/array.json");

            assertEquals(1, scenarios.size());
            assertEquals("bare array shape", scenarios.get(0).getDescription());
        }

        @Test
        @DisplayName("load() refuses a file holding more than one scenario")
        void loadRejectsMultiScenarioFiles() {
            IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                    () -> ScenarioLoader.load("scenarios/suite.json"));

            assertTrue(thrown.getMessage().contains("loadAll"), thrown.getMessage());
        }
    }

    @Nested
    @DisplayName("raw step access")
    class RawAccess {

        @Test
        @DisplayName("a step keeps its JSON so handlers can claim their own sections")
        void stepExposesItsSections() {
            ScenarioDefinition scenario = ScenarioLoader.load("scenarios/single.json");
            StepDefinition step = scenario.getSteps().get(0);

            assertEquals("create", step.getName());
            assertEquals("http", step.getType());
            assertNotNull(step.section("request"));
            assertEquals("POST", step.section("request").get("method").getAsString());
            assertTrue(step.sections("assertions").containsKey("http"));
            assertNull(step.section("publish"));
        }

        @Test
        @DisplayName("an absent block yields an empty map rather than null")
        void missingSectionsAreEmpty() {
            ScenarioDefinition scenario = ScenarioLoader.load("scenarios/single.json");
            StepDefinition step = scenario.getSteps().get(0);

            assertTrue(step.sections("seed").isEmpty());
        }
    }

    @Nested
    @DisplayName("validation")
    class Validation {

        private static String messageOf(String resource) {
            return assertThrows(IllegalArgumentException.class,
                    () -> ScenarioLoader.loadAll(resource)).getMessage();
        }

        @Test
        void rejectsAStepWithoutAType() {
            String message = messageOf("scenarios/missing-type.json");

            assertTrue(message.contains("must declare a 'type'"), message);
            assertTrue(message.contains("nameless"), message);
        }

        @Test
        void rejectsAnHttpStepWithoutARequest() {
            String message = messageOf("scenarios/http-without-request.json");

            assertTrue(message.contains("type 'http' but no 'request' block"), message);
        }

        @Test
        void rejectsARequestWithoutAPath() {
            String message = messageOf("scenarios/request-without-path.json");

            assertTrue(message.contains("requires a 'path'"), message);
        }

        @Test
        void rejectsAScenarioWithNoSteps() {
            String message = messageOf("scenarios/no-steps.json");

            assertTrue(message.contains("at least one step"), message);
        }

        @Test
        @DisplayName("an assertion block that is not an object is caught at load time")
        void rejectsMalformedAssertionBlocks() {
            String message = messageOf("scenarios/malformed-assertion.json");

            assertTrue(message.contains("assertions.http"), message);
            assertTrue(message.contains("must be an object"), message);
        }

        @Test
        @DisplayName("the failure names the file so the author knows where to look")
        void errorsNameTheFile() {
            String message = messageOf("scenarios/missing-type.json");

            assertTrue(message.contains("scenarios/missing-type.json"), message);
        }

        @Test
        void rejectsAMissingFile() {
            String message = messageOf("scenarios/does-not-exist.json");

            assertTrue(message.contains("not found on classpath"), message);
        }
    }
}
