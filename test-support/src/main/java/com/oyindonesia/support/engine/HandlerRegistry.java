package com.oyindonesia.support.engine;

import com.oyindonesia.support.handlers.DatabaseAssertionHandler;
import com.oyindonesia.support.handlers.DatabaseSeedHandler;
import com.oyindonesia.support.handlers.EventTriggerHandler;
import com.oyindonesia.support.handlers.HttpAssertionHandler;
import com.oyindonesia.support.handlers.HttpTriggerHandler;
import com.oyindonesia.support.handlers.RabbitMqAssertionHandler;
import com.oyindonesia.support.handlers.RabbitMqSeedHandler;
import com.oyindonesia.support.handlers.RedisAssertionHandler;
import com.oyindonesia.support.handlers.RedisSeedHandler;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The set of backends a scenario may use, looked up by the key that appears in the
 * scenario JSON.
 *
 * <p>Supporting a new backend means writing a handler and registering it here or on
 * a per-suite instance — not editing the executor. Registration is also what makes
 * an unknown key a clear error at the point of use ("unknown assertion 'kafka';
 * registered: database, http, rabbitmq, redis") rather than a silently skipped
 * block, which is how a typo used to turn into a test that asserted nothing.</p>
 */
public final class HandlerRegistry {

    private final Map<String, SeedHandler> seedHandlers = new LinkedHashMap<>();
    private final Map<String, TriggerHandler> triggerHandlers = new LinkedHashMap<>();
    private final Map<String, AssertionHandler> assertionHandlers = new LinkedHashMap<>();

    /** A registry preloaded with the backends this repository ships. */
    public static HandlerRegistry withDefaults() {
        return new HandlerRegistry()
                .registerSeed(new DatabaseSeedHandler())
                .registerSeed(new RedisSeedHandler())
                .registerSeed(new RabbitMqSeedHandler())
                .registerTrigger(new HttpTriggerHandler())
                .registerTrigger(new EventTriggerHandler())
                .registerAssertion(new HttpAssertionHandler())
                .registerAssertion(new DatabaseAssertionHandler())
                .registerAssertion(new RabbitMqAssertionHandler())
                .registerAssertion(new RedisAssertionHandler());
    }

    /** An empty registry, for suites that want to compose their own vocabulary. */
    public static HandlerRegistry empty() {
        return new HandlerRegistry();
    }

    public HandlerRegistry registerSeed(SeedHandler handler) {
        seedHandlers.put(handler.key(), handler);
        return this;
    }

    public HandlerRegistry registerTrigger(TriggerHandler handler) {
        triggerHandlers.put(handler.type(), handler);
        return this;
    }

    public HandlerRegistry registerAssertion(AssertionHandler handler) {
        assertionHandlers.put(handler.key(), handler);
        return this;
    }

    public SeedHandler seedFor(String key) {
        SeedHandler handler = seedHandlers.get(key);
        if (handler == null) {
            throw new IllegalArgumentException(unknown("seed", key, seedHandlers.keySet()));
        }
        return handler;
    }

    public TriggerHandler triggerFor(String type) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException(
                    "Step is missing 'type'. Expected one of: " + String.join(", ", triggerHandlers.keySet()));
        }
        TriggerHandler handler = triggerHandlers.get(type.toLowerCase());
        if (handler == null) {
            throw new IllegalArgumentException(unknown("step type", type, triggerHandlers.keySet()));
        }
        return handler;
    }

    public AssertionHandler assertionFor(String key) {
        AssertionHandler handler = assertionHandlers.get(key);
        if (handler == null) {
            throw new IllegalArgumentException(unknown("assertion", key, assertionHandlers.keySet()));
        }
        return handler;
    }

    public Set<String> seedKeys() {
        return seedHandlers.keySet();
    }

    public Set<String> triggerTypes() {
        return triggerHandlers.keySet();
    }

    public Set<String> assertionKeys() {
        return assertionHandlers.keySet();
    }

    private static String unknown(String kind, String key, Set<String> registered) {
        return "Unknown " + kind + " '" + key + "'. Registered: " + String.join(", ", registered);
    }
}
