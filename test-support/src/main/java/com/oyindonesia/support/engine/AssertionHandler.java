package com.oyindonesia.support.engine;

import com.google.gson.JsonObject;

/**
 * Checks one aspect of the system's state after a step's trigger has run.
 *
 * <p>As with {@link SeedHandler}, {@link #key()} is the JSON key claimed inside
 * {@code step.assertions}.</p>
 */
public interface AssertionHandler {

    /** The {@code step.assertions} key this handler is responsible for. */
    String key();

    /**
     * Verifies the expectation described by {@code config}, throwing on mismatch.
     *
     * <p>Implementations should assume this may be called repeatedly — see
     * {@link #supportsGenericRetry()}.</p>
     *
     * @param config  the JSON object found under {@code step.assertions.<key>}
     * @param context connections, configuration and prior step responses
     */
    void verify(JsonObject config, ExecutionContext context) throws Exception;

    /**
     * Whether the executor may re-run {@link #verify} while waiting for an
     * asynchronous side effect to land.
     *
     * <p>Return {@code false} when re-running would be wrong rather than merely
     * wasteful: an assertion against an already-captured HTTP response can never
     * change its answer, and an assertion that consumes from a queue destroys the
     * evidence it is inspecting. Handlers in the second category are expected to
     * manage their own waiting internally.</p>
     */
    default boolean supportsGenericRetry() {
        return true;
    }
}
