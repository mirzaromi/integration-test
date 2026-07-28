package com.oyindonesia.support.scenario;

import java.util.Map;

/**
 * Asserts about a cached value.
 *
 * <p>Set {@code "exists": false} to assert the key is absent, which is how a scenario
 * proves an eviction or a deliberate cache bypass.</p>
 */
public class RedisAssertionDefinition {

    private String key;
    private Map<String, Object> match;
    private Boolean exists;  // absent means "the key must exist"

    public String getKey() { return key; }

    public Map<String, Object> getMatch() { return match; }

    public boolean expectsKey() { return exists == null || exists; }
}
