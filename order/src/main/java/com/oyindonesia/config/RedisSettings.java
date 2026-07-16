package com.oyindonesia.config;

import redis.clients.jedis.JedisPooled;

public class RedisSettings {

    public String host() {
        return env("REDIS_HOST", "localhost");
    }

    public int port() {
        return Integer.parseInt(env("REDIS_PORT", "6379"));
    }

    public JedisPooled createJedisPooled() {
        return new JedisPooled(host(), port());
    }

    private static String env(String key, String defaultValue) {
        String property = System.getProperty(key);
        if (property != null && !property.isBlank()) {
            return property;
        }
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
