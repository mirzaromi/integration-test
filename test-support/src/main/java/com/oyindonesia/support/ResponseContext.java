package com.oyindonesia.support;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.Map;

/**
 * Holds the HTTP response body as a key-value map and resolves
 * "$response.<field>" placeholders used in assertion definitions.
 *
 * Example: a scenario JSON field value of "$response.id" will be resolved
 * to the actual "id" value from the HTTP response at runtime.
 */
public final class ResponseContext {

    public static final String PREFIX = "$response.";

    private static final Gson GSON = new Gson();

    private ResponseContext() {
    }

    /**
     * Parses a JSON response body string into a flat string-keyed map.
     */
    public static Map<String, Object> from(String responseBodyJson) {
        return GSON.fromJson(responseBodyJson,
                new TypeToken<Map<String, Object>>() {}.getType());
    }

    /**
     * Resolves a value against the response context.
     *
     * - If value is a String starting with "$response.", look up the field name in context.
     * - Otherwise, return value unchanged.
     *
     * Example:
     *   resolve("$response.id", {"id": 42.0}) → 42.0
     *   resolve("Alice",        {...})          → "Alice"
     */
    public static Object resolve(Object value, Map<String, Object> context) {
        if (value instanceof String str && str.startsWith(PREFIX)) {
            String fieldName = str.substring(PREFIX.length());
            return context.get(fieldName);
        }
        return value;
    }
}
