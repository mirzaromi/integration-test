package com.oyindonesia.support.engine;

import com.google.gson.JsonObject;

/**
 * Puts state in place before a step's trigger runs.
 *
 * <p>The handler's {@link #key()} is the JSON key it claims inside {@code step.seed},
 * so a handler returning {@code "kafka"} is selected by:</p>
 *
 * <pre>
 *   "seed": { "kafka": { "topic": "orders", "message": { ... } } }
 * </pre>
 *
 * <p>Each handler deserializes its own slice of JSON, which is what keeps the engine
 * from needing a compile-time list of every backend it supports.</p>
 */
public interface SeedHandler {

    /** The {@code step.seed} key this handler is responsible for. */
    String key();

    /**
     * Applies the seed described by {@code config}.
     *
     * @param config  the JSON object found under {@code step.seed.<key>}
     * @param context connections, configuration and prior step responses
     */
    void seed(JsonObject config, ExecutionContext context) throws Exception;
}
