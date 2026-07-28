package com.oyindonesia.support.scenario;

import java.util.Map;

/**
 * Asserts about a message on a queue.
 *
 * <p>Set {@code "empty": true} to assert that nothing was published, which is how a
 * scenario proves a failed operation did not emit an event.</p>
 */
public class RabbitMqAssertionDefinition {

    private String queue;
    private Map<String, Object> message;  // expected message fields (supports $response.* placeholders)
    private Boolean empty;                // absent means "a message must be waiting"

    public String getQueue() { return queue; }

    public Map<String, Object> getMessage() { return message; }

    public boolean expectsMessage() { return empty == null || !empty; }
}
