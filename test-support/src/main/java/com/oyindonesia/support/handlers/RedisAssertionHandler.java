package com.oyindonesia.support.handlers;

import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.oyindonesia.support.AssertionUtils;
import com.oyindonesia.support.engine.AssertionHandler;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.scenario.RedisAssertionDefinition;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Checks that a cache key holds — or deliberately does not hold — the expected value. */
public class RedisAssertionHandler implements AssertionHandler {

    @Override
    public String key() {
        return "redis";
    }

    @Override
    public void verify(JsonObject config, ExecutionContext context) {
        RedisAssertionDefinition definition =
                context.gson().fromJson(config, RedisAssertionDefinition.class);
        if (definition.getKey() == null || definition.getKey().isBlank()) {
            throw new IllegalArgumentException("Redis assertion requires a 'key'");
        }

        String key = context.responses().resolveTemplate(definition.getKey());
        String cached = context.connections().redis().get(key);

        if (!definition.expectsKey()) {
            assertNull(cached, "[Redis] Expected key to be absent but it held: " + cached);
            return;
        }

        assertNotNull(cached, "[Redis] Expected key to exist: " + key);
        if (definition.getMatch() == null) {
            return;
        }

        Map<String, Object> actual = context.gson().fromJson(
                cached, new TypeToken<Map<String, Object>>() {}.getType());
        assertNotNull(actual, "[Redis] Cached value for '" + key + "' is not a JSON object: " + cached);

        for (Map.Entry<String, Object> entry : definition.getMatch().entrySet()) {
            Object expected = context.responses().resolve(entry.getValue());
            Object actualValue = actual.get(entry.getKey());

            if (AssertionUtils.requiresPresence(expected)) {
                assertNotNull(actualValue, "[Redis] Cached value missing field: " + entry.getKey());
            }
            AssertionUtils.assertValuesEqual(entry.getKey(), expected, actualValue);
        }
    }
}
