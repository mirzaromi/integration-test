package com.oyindonesia.support.engine;

import com.google.gson.JsonObject;
import com.oyindonesia.support.env.ScenarioEnvironment;

import java.time.Duration;

/**
 * How long an assertion may keep retrying, and how often.
 *
 * <p>Any assertion block may carry {@code awaitSeconds} and {@code pollMillis}; both
 * fall back to suite-wide defaults from {@link ScenarioEnvironment}. Reading them the
 * same way for every backend is what makes waiting a property of the engine rather
 * than something each assertion type reinvents.</p>
 */
public record AwaitSettings(Duration timeout, Duration pollInterval) {

    public static final AwaitSettings IMMEDIATE = new AwaitSettings(Duration.ZERO, Duration.ofMillis(1));

    /** Reads the budget declared on an assertion, falling back to the suite defaults. */
    public static AwaitSettings from(JsonObject config, ScenarioEnvironment environment) {
        int seconds = intMember(config, "awaitSeconds", environment.defaultAwaitSeconds());
        long pollMillis = intMember(config, "pollMillis", (int) environment.pollIntervalMillis());
        return new AwaitSettings(Duration.ofSeconds(Math.max(0, seconds)),
                Duration.ofMillis(Math.max(1, pollMillis)));
    }

    private static int intMember(JsonObject config, String member, int defaultValue) {
        if (config == null || !config.has(member) || config.get(member).isJsonNull()) {
            return defaultValue;
        }
        try {
            return config.get(member).getAsInt();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(
                    "Assertion field '" + member + "' must be an integer but was " + config.get(member), e);
        }
    }
}
