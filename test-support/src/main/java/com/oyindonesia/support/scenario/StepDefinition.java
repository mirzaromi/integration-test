package com.oyindonesia.support.scenario;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One step of a scenario: optionally seed some state, perform exactly one trigger,
 * then optionally assert on the result.
 *
 * <p>Beyond {@code name} and {@code type} the step keeps its raw JSON rather than a
 * fixed set of typed fields. Each handler deserializes the section it owns, so
 * teaching the engine about a new backend does not mean adding a field here.</p>
 */
public class StepDefinition {

    private String name;
    private String type;
    private JsonObject raw;

    /** Used by the loader's deserializer; scenarios are never constructed by hand. */
    public static StepDefinition of(String name, String type, JsonObject raw) {
        StepDefinition step = new StepDefinition();
        step.name = name;
        step.type = type;
        step.raw = raw == null ? new JsonObject() : raw;
        return step;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    /** The step exactly as it appeared in the scenario file. */
    public JsonObject raw() {
        return raw == null ? new JsonObject() : raw;
    }

    /**
     * Returns the object under {@code key}, or {@code null} when the step does not
     * declare one.
     *
     * @throws IllegalArgumentException if the key is present but not an object
     */
    public JsonObject section(String key) {
        JsonObject root = raw();
        if (!root.has(key) || root.get(key).isJsonNull()) {
            return null;
        }
        JsonElement element = root.get(key);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException(
                    "Step '" + describe() + "': '" + key + "' must be an object but was " + element);
        }
        return element.getAsJsonObject();
    }

    /**
     * Returns the child objects of {@code parentKey} keyed by their name — the
     * handler-selecting keys under {@code seed} or {@code assertions}.
     *
     * <p>Insertion order is preserved so seeds run in the order the file lists them.</p>
     */
    public Map<String, JsonObject> sections(String parentKey) {
        JsonObject parent = section(parentKey);
        if (parent == null) {
            return Collections.emptyMap();
        }

        Map<String, JsonObject> sections = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : parent.entrySet()) {
            JsonElement value = entry.getValue();
            if (value.isJsonNull()) {
                continue;
            }
            if (!value.isJsonObject()) {
                throw new IllegalArgumentException(
                        "Step '" + describe() + "': " + parentKey + "." + entry.getKey()
                                + " must be an object but was " + value);
            }
            sections.put(entry.getKey(), value.getAsJsonObject());
        }
        return sections;
    }

    /** A human-readable identifier for error messages. */
    public String describe() {
        return name != null && !name.isBlank() ? name : (type != null ? type + " step" : "unnamed step");
    }
}
