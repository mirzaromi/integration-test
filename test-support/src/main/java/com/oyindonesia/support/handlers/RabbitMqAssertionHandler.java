package com.oyindonesia.support.handlers;

import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.oyindonesia.support.AssertionUtils;
import com.oyindonesia.support.engine.AssertionHandler;
import com.oyindonesia.support.engine.AwaitSettings;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.scenario.RabbitMqAssertionDefinition;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.GetResponse;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Checks that a message was — or deliberately was not — published to a queue.
 *
 * <p>Reading a message consumes it, so this handler opts out of the executor's generic
 * retry and waits for itself: it polls only for <em>arrival</em>, then asserts the
 * message's fields exactly once. Retrying the whole assertion would throw away the
 * message on the first field mismatch and report a misleading "no message" failure on
 * the next attempt.</p>
 */
public class RabbitMqAssertionHandler implements AssertionHandler {

    @Override
    public String key() {
        return "rabbitmq";
    }

    @Override
    public boolean supportsGenericRetry() {
        return false;
    }

    @Override
    public void verify(JsonObject config, ExecutionContext context) throws Exception {
        RabbitMqAssertionDefinition definition =
                context.gson().fromJson(config, RabbitMqAssertionDefinition.class);
        if (definition.getQueue() == null || definition.getQueue().isBlank()) {
            throw new IllegalArgumentException("RabbitMQ assertion requires a 'queue'");
        }

        try (Channel channel = context.connections().rabbitChannel()) {
            if (!definition.expectsMessage()) {
                GetResponse message = channel.basicGet(definition.getQueue(), true);
                assertNull(message, "[RabbitMQ] Expected no message on queue '" + definition.getQueue()
                        + "' but found: " + bodyOf(message));
                return;
            }

            AwaitSettings await = AwaitSettings.from(config, context.environment());
            GetResponse message = awaitMessage(channel, definition.getQueue(), await);
            assertNotNull(message, "[RabbitMQ] Expected a message on queue '" + definition.getQueue()
                    + "' within " + await.timeout().toMillis() + "ms");

            if (definition.getMessage() == null) {
                return;
            }

            Map<String, Object> actual = context.gson().fromJson(
                    bodyOf(message), new TypeToken<Map<String, Object>>() {}.getType());
            assertNotNull(actual, "[RabbitMQ] Message body is not a JSON object: " + bodyOf(message));

            for (Map.Entry<String, Object> entry : definition.getMessage().entrySet()) {
                Object expected = context.responses().resolve(entry.getValue());
                Object actualValue = actual.get(entry.getKey());

                if (AssertionUtils.requiresPresence(expected)) {
                    assertNotNull(actualValue, "[RabbitMQ] Message missing field: " + entry.getKey());
                }
                AssertionUtils.assertValuesEqual(entry.getKey(), expected, actualValue);
            }
        }
    }

    /** Polls for a message's arrival, returning as soon as one appears. */
    private static GetResponse awaitMessage(Channel channel, String queue, AwaitSettings await)
            throws Exception {
        long deadlineNanos = System.nanoTime() + await.timeout().toNanos();
        while (true) {
            GetResponse message = channel.basicGet(queue, true);
            if (message != null) {
                return message;
            }
            if (System.nanoTime() >= deadlineNanos) {
                return null;
            }
            try {
                Thread.sleep(Math.max(1L, await.pollInterval().toMillis()));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for a message on " + queue, e);
            }
        }
    }

    private static String bodyOf(GetResponse message) {
        return message == null ? "<none>" : new String(message.getBody(), StandardCharsets.UTF_8);
    }
}
