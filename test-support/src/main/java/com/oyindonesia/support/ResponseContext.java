package com.oyindonesia.support;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;
import com.oyindonesia.support.engine.HttpExchange;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Carries values between the steps of a scenario.
 *
 * <p>Each HTTP step's response body is recorded here, and later steps refer back to
 * it with {@code $response.field} or {@code $step[0].response.field}. Paths may
 * descend into nested objects and index into arrays
 * ({@code $response.items[0].sku}), which is what allows a step to act on something
 * an earlier step created.</p>
 */
public final class ResponseContext {

    private static final Gson GSON = new Gson();

    /** Matches a placeholder embedded in a larger string, e.g. {@code order:$response.id}. */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$([a-zA-Z0-9_\\[\\].]+)");

    /** Splits a resolved path into field names and array indexes. */
    private static final Pattern PATH_TOKEN = Pattern.compile("([^.\\[\\]]+)|\\[(\\d+)]");

    private final Map<String, Object> stepResponses = new HashMap<>();
    private final Map<Integer, HttpExchange> exchanges = new HashMap<>();

    private HttpExchange lastExchange;

    // -----------------------------------------------------------------------
    // Recording
    // -----------------------------------------------------------------------

    /** Records a step's response body so later steps can refer to its fields. */
    public void addResponse(int stepIndex, String responseBodyJson) {
        if (responseBodyJson == null || responseBodyJson.isBlank()) {
            return;
        }
        Object parsed;
        try {
            parsed = GSON.fromJson(responseBodyJson, new TypeToken<Map<String, Object>>() {}.getType());
        } catch (Exception e) {
            // A non-JSON body is legitimate (an error page, a plain-text 500). It simply
            // cannot be referenced by path, so record nothing rather than failing the step
            // here — the assertion that cares will report the real problem.
            return;
        }
        if (parsed == null) {
            return;
        }
        stepResponses.put("step[" + stepIndex + "]", parsed);
        stepResponses.put("response", parsed);
    }

    /** Records the full exchange (status included) for the HTTP assertion to check. */
    public void recordExchange(int stepIndex, HttpExchange exchange) {
        exchanges.put(stepIndex, exchange);
        lastExchange = exchange;
        addResponse(stepIndex, exchange.body());
    }

    /** The most recent HTTP exchange, or {@code null} if this scenario has made none. */
    public HttpExchange lastExchange() {
        return lastExchange;
    }

    public HttpExchange exchangeAt(int stepIndex) {
        return exchanges.get(stepIndex);
    }

    // -----------------------------------------------------------------------
    // Resolution
    // -----------------------------------------------------------------------

    /**
     * Resolves a placeholder to the value it points at, leaving everything else alone.
     *
     * <p>Only strings that actually name a path are resolved. Assertion operators such
     * as {@code $IGNORE} and {@code $MATCHES: ...} also begin with {@code $} and are
     * passed through untouched for the assertion layer to interpret.</p>
     */
    public Object resolve(Object value) {
        if (value instanceof String str && isPathReference(str)) {
            return extractValue(str);
        }
        return value;
    }

    /** Substitutes every placeholder inside a string, e.g. a URL path or a Redis key. */
    public String resolveTemplate(String template) {
        if (template == null || template.indexOf('$') < 0) {
            return template;
        }

        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String placeholder = matcher.group(0);
            String replacement = placeholder;
            if (isPathReference(placeholder)) {
                Object resolved = extractValue(placeholder);
                if (resolved != null) {
                    replacement = stringify(resolved);
                }
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * Resolves placeholders throughout a JSON tree, so a request body or a published
     * message can be built from earlier steps' output.
     *
     * <p>A string that is exactly one placeholder adopts the referenced value's type —
     * {@code "$response.id"} becomes the number {@code 7}, not the string {@code "7"} —
     * while a placeholder embedded in surrounding text is substituted textually.</p>
     */
    public JsonElement resolveDeep(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return element;
        }
        if (element.isJsonObject()) {
            JsonObject source = element.getAsJsonObject();
            JsonObject result = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
                result.add(entry.getKey(), resolveDeep(entry.getValue()));
            }
            return result;
        }
        if (element.isJsonArray()) {
            JsonArray source = element.getAsJsonArray();
            JsonArray result = new JsonArray();
            for (JsonElement item : source) {
                result.add(resolveDeep(item));
            }
            return result;
        }

        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isString()) {
            return element;
        }
        String text = primitive.getAsString();

        // Exactly one placeholder and nothing else: keep the referenced value's type, so a
        // numeric id reaches the service as a number rather than as a quoted string.
        if (isPathReference(text) && PLACEHOLDER.matcher(text).matches()) {
            return toJson(extractValue(text));
        }

        // Otherwise substitute any placeholders embedded in the surrounding text.
        // resolveTemplate leaves operators and plain strings untouched.
        String substituted = resolveTemplate(text);
        return substituted.equals(text) ? element : new JsonPrimitive(substituted);
    }

    // -----------------------------------------------------------------------
    // Internals
    // -----------------------------------------------------------------------

    /** Whether a {@code $}-prefixed string names a recorded response rather than an operator. */
    private static boolean isPathReference(String value) {
        return value.startsWith("$response") || value.startsWith("$step[");
    }

    private Object extractValue(String path) {
        String remaining = path.substring(1);
        String rootKey;

        if (remaining.startsWith("step[")) {
            int close = remaining.indexOf(']');
            if (close < 0) {
                return null;
            }
            rootKey = remaining.substring(0, close + 1);
            remaining = remaining.substring(close + 1);
            remaining = stripLeadingDot(remaining);
            // `step[0].response.field` and `step[0].field` both address the same thing.
            if (remaining.equals("response")) {
                remaining = "";
            } else if (remaining.startsWith("response.") || remaining.startsWith("response[")) {
                remaining = stripLeadingDot(remaining.substring("response".length()));
            }
        } else if (remaining.equals("response")
                || remaining.startsWith("response.")
                || remaining.startsWith("response[")) {
            rootKey = "response";
            remaining = stripLeadingDot(remaining.substring("response".length()));
        } else {
            return null;
        }

        Object current = stepResponses.get(rootKey);
        if (current == null || remaining.isEmpty()) {
            return current;
        }
        return walk(current, remaining);
    }

    private static String stripLeadingDot(String value) {
        return value.startsWith(".") ? value.substring(1) : value;
    }

    @SuppressWarnings("unchecked")
    private static Object walk(Object root, String path) {
        Object current = root;
        Matcher matcher = PATH_TOKEN.matcher(path);

        while (matcher.find()) {
            if (current == null) {
                return null;
            }
            String field = matcher.group(1);
            if (field != null) {
                if (!(current instanceof Map)) {
                    return null;
                }
                current = ((Map<String, Object>) current).get(field);
                continue;
            }

            int index = Integer.parseInt(matcher.group(2));
            if (!(current instanceof List<?> list) || index >= list.size()) {
                return null;
            }
            current = list.get(index);
        }
        return current;
    }

    /** Renders a resolved value for textual substitution, keeping whole numbers integral. */
    private static String stringify(Object value) {
        if (value instanceof Double d && d == Math.floor(d) && !Double.isInfinite(d)) {
            return String.valueOf(d.longValue());
        }
        return String.valueOf(value);
    }

    private static JsonElement toJson(Object value) {
        if (value == null) {
            return JsonNull.INSTANCE;
        }
        if (value instanceof Double d && d == Math.floor(d) && !Double.isInfinite(d)) {
            return new JsonPrimitive(d.longValue());
        }
        return GSON.toJsonTree(value);
    }
}
