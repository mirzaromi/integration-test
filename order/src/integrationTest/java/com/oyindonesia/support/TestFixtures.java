package com.oyindonesia.support;

import com.google.gson.Gson;
import com.oyindonesia.config.GsonFactory;
import com.oyindonesia.model.CreateOrderRequest;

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
}
