package com.oyindonesia.support.handlers;

import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.oyindonesia.support.AssertionUtils;
import com.oyindonesia.support.engine.AssertionHandler;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.engine.HttpExchange;
import com.oyindonesia.support.scenario.HttpAssertionDefinition;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Checks the status and body of the HTTP response captured by this step's trigger. */
public class HttpAssertionHandler implements AssertionHandler {

    @Override
    public String key() {
        return "http";
    }

    /** The response is already captured; re-reading it could never produce a new answer. */
    @Override
    public boolean supportsGenericRetry() {
        return false;
    }

    @Override
    public void verify(JsonObject config, ExecutionContext context) {
        HttpExchange exchange = context.responses().lastExchange();
        if (exchange == null) {
            throw new IllegalStateException(
                    "This step asserts on an HTTP response but made no HTTP request. "
                            + "Give the step \"type\": \"http\", or remove the 'http' assertion.");
        }

        HttpAssertionDefinition expected = context.gson().fromJson(config, HttpAssertionDefinition.class);
        assertEquals(expected.getStatus(), exchange.status(),
                "[HTTP] Status mismatch – body: " + exchange.body());

        if (expected.getBody() == null) {
            return;
        }

        Map<String, Object> actualBody = context.gson().fromJson(
                exchange.body(), new TypeToken<Map<String, Object>>() {}.getType());
        assertNotNull(actualBody,
                "[HTTP] Expected a JSON object body to assert against but got: " + exchange.body());

        for (Map.Entry<String, Object> entry : expected.getBody().entrySet()) {
            Object expectedValue = context.responses().resolve(entry.getValue());
            Object actualValue = actualBody.get(entry.getKey());

            if (AssertionUtils.requiresPresence(expectedValue)) {
                assertNotNull(actualValue, "[HTTP] Response body missing field: " + entry.getKey());
            }
            AssertionUtils.assertValuesEqual(entry.getKey(), expectedValue, actualValue);
        }
    }
}
