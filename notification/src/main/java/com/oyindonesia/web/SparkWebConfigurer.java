package com.oyindonesia.web;

import com.google.gson.Gson;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static spark.Spark.afterAfter;
import static spark.Spark.before;
import static spark.Spark.exception;

@Singleton
public class SparkWebConfigurer {

    private static final Logger log = LoggerFactory.getLogger(SparkWebConfigurer.class);

    private final Gson gson;

    @Inject
    public SparkWebConfigurer(Gson gson) {
        this.gson = gson;
    }

    public void configure(String serviceName) {
        before((request, response) -> log.info("[{}] --> {} {}",
                serviceName,
                request.requestMethod(),
                request.pathInfo()));

        afterAfter((request, response) -> log.info("[{}] <-- {} {} status={}",
                serviceName,
                request.requestMethod(),
                request.pathInfo(),
                response.status()));

        exception(Exception.class, (e, request, response) -> {
            log.error("[{}] Unhandled exception for {} {}",
                    serviceName,
                    request.requestMethod(),
                    request.pathInfo(),
                    e);
            response.type("application/json");
            response.status(500);
            response.body(gson.toJson(new ErrorResponse("internal server error: " + e.getMessage())));
        });

        log.info("Spark filters and exception handler registered for {}", serviceName);
    }
}
