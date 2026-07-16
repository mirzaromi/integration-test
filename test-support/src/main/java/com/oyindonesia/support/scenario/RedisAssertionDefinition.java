package com.oyindonesia.support.scenario;

import java.util.Map;

public class RedisAssertionDefinition {

    private String key;
    private Map<String, Object> match;

    public String getKey() {
        return key;
    }

    public Map<String, Object> getMatch() {
        return match;
    }
}
