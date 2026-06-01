package com.oyindonesia.support;

import com.google.gson.Gson;
import com.oyindonesia.config.GsonFactory;
import com.oyindonesia.model.CreateNotificationRequest;

/**
 * Shared sample JSON / request builders for unit tests.
 * This is not a test class — it has no {@code @Test} methods.
 * Run tests with {@code ./gradlew :notification:test}.
 */
public final class TestFixtures {

    private static final Gson GSON = GsonFactory.create();

    private TestFixtures() {
    }

    public static CreateNotificationRequest validCreateNotificationRequest() {
        return GSON.fromJson(
                """
                        {
                          "orderId": 1,
                          "message": "Your order has been placed",
                          "channel": "email"
                        }
                        """,
                CreateNotificationRequest.class
        );
    }

    public static Gson gson() {
        return GSON;
    }
}
