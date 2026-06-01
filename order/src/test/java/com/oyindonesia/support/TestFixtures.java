package com.oyindonesia.support;

import com.google.gson.Gson;
import com.oyindonesia.config.GsonFactory;
import com.oyindonesia.model.CreateOrderRequest;

/**
 * Shared sample JSON / request builders for unit tests.
 * This is not a test class — it has no {@code @Test} methods.
 * Run tests with {@code ./gradlew :order:test}.
 */
public final class TestFixtures {

    private static final Gson GSON = GsonFactory.create();

    private TestFixtures() {
    }

    public static CreateOrderRequest validCreateOrderRequest() {
        return GSON.fromJson(
                """
                        {
                          "customerName": "Alice",
                          "item": "Coffee",
                          "quantity": 2
                        }
                        """,
                CreateOrderRequest.class
        );
    }

    public static Gson gson() {
        return GSON;
    }
}
