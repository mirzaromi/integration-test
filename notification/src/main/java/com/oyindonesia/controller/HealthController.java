package com.oyindonesia.controller;

import com.google.inject.Inject;
import com.google.inject.Singleton;

import static spark.Spark.get;

@Singleton
public class HealthController {

    @Inject
    public HealthController() {
    }

    public void registerRoutes() {
        get("/health", (req, res) -> {
            res.type("application/json");
            return "{\"status\":\"UP\",\"service\":\"notification\"}";
        });

        get("/", (req, res) -> "notification service");
    }
}
