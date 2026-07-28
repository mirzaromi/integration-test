package com.oyindonesia.support.scenario;

import java.util.Map;

/**
 * Pre-populates a cache entry before a step runs.
 *
 * <p>{@code ttlSeconds} is optional; when set the key is written with an expiry, which
 * lets a scenario exercise expiry-dependent behaviour.</p>
 */
public class RedisSeedDefinition {

    private String key;
    private Map<String, Object> value;
    private Integer ttlSeconds;

    public String getKey() { return key; }

    public Map<String, Object> getValue() { return value; }

    public Integer getTtlSeconds() { return ttlSeconds; }
}
