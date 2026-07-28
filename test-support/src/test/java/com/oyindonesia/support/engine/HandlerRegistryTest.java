package com.oyindonesia.support.engine;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandlerRegistryTest {

    /** Stands in for a backend the engine does not ship with. */
    private static final class KafkaAssertionHandler implements AssertionHandler {
        @Override
        public String key() {
            return "kafka";
        }

        @Override
        public void verify(JsonObject config, ExecutionContext context) {
            // Not exercised here; registration is what this test is about.
        }
    }

    @Test
    @DisplayName("ships the backends this repository uses")
    void defaultsCoverBuiltInBackends() {
        HandlerRegistry registry = HandlerRegistry.withDefaults();

        assertTrue(registry.seedKeys().containsAll(java.util.List.of("database", "redis", "rabbitmq")));
        assertTrue(registry.triggerTypes().containsAll(java.util.List.of("http", "event")));
        assertTrue(registry.assertionKeys()
                .containsAll(java.util.List.of("http", "database", "rabbitmq", "redis")));
    }

    @Test
    @DisplayName("a new backend is added by registering a handler, not by editing the executor")
    void acceptsAdditionalHandlers() {
        KafkaAssertionHandler kafka = new KafkaAssertionHandler();
        HandlerRegistry registry = HandlerRegistry.withDefaults().registerAssertion(kafka);

        assertSame(kafka, registry.assertionFor("kafka"));
        // The built-ins are untouched by the addition.
        assertEquals("database", registry.assertionFor("database").key());
    }

    @Test
    @DisplayName("an unknown key names the keys that are registered")
    void unknownKeyListsWhatIsAvailable() {
        HandlerRegistry registry = HandlerRegistry.withDefaults();

        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> registry.assertionFor("postgres"));

        assertTrue(thrown.getMessage().contains("postgres"), thrown.getMessage());
        assertTrue(thrown.getMessage().contains("database"), thrown.getMessage());
    }

    @Test
    @DisplayName("a missing step type is reported as such rather than as an unknown type")
    void missingStepTypeIsReportedClearly() {
        HandlerRegistry registry = HandlerRegistry.withDefaults();

        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> registry.triggerFor(null));

        assertTrue(thrown.getMessage().contains("missing 'type'"), thrown.getMessage());
    }

    @Test
    @DisplayName("step type matching is case-insensitive")
    void stepTypeIsCaseInsensitive() {
        HandlerRegistry registry = HandlerRegistry.withDefaults();

        assertEquals("http", registry.triggerFor("HTTP").type());
    }

    @Test
    @DisplayName("an empty registry rejects everything, so a custom vocabulary is explicit")
    void emptyRegistryRejectsBuiltIns() {
        HandlerRegistry registry = HandlerRegistry.empty();

        assertThrows(IllegalArgumentException.class, () -> registry.assertionFor("database"));
    }
}
