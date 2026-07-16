package com.oyindonesia.support;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

    /**
     * Resolves all "$response.&lt;field&gt;" placeholders embedded inside a string template.
     *
     * Example:
     *   resolveTemplate("order:$response.id", {"id": 42.0}) → "order:42"
     */
    public static String resolveTemplate(String template, Map<String, Object> context) {
        Pattern pattern = Pattern.compile(Pattern.quote(PREFIX) + "(\\w+)");
        Matcher matcher = pattern.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String fieldName = matcher.group(1);
            Object resolved = context.get(fieldName);
            String replacement = resolved == null ? matcher.group(0)
                    : String.valueOf(resolved instanceof Double d && d == Math.floor(d) && !Double.isInfinite(d)
                            ? d.longValue() : resolved);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
