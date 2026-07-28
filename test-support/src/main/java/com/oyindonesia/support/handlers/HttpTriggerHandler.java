package com.oyindonesia.support.handlers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.engine.HttpExchange;
import com.oyindonesia.support.engine.TriggerHandler;
import com.oyindonesia.support.scenario.RequestDefinition;
import com.oyindonesia.support.scenario.StepDefinition;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Calls the service under test over HTTP and records the response for later steps. */
public class HttpTriggerHandler implements TriggerHandler {

    @Override
    public String type() {
        return "http";
    }

    @Override
    public void trigger(StepDefinition step, int stepIndex, ExecutionContext context) throws Exception {
        JsonObject requestJson = step.section("request");
        if (requestJson == null) {
            throw new IllegalArgumentException(
                    "Step '" + step.describe() + "' has type 'http' but no 'request' block");
        }

        RequestDefinition request = context.gson().fromJson(requestJson, RequestDefinition.class);
        if (request.getMethod() == null || request.getPath() == null) {
            throw new IllegalArgumentException(
                    "Step '" + step.describe() + "': request requires both 'method' and 'path'");
        }

        String path = context.responses().resolveTemplate(request.getPath());
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(context.environment().requireBaseUrl() + path));

        if (request.getHeaders() != null) {
            request.getHeaders().forEach(builder::header);
        }

        // Resolving the body lets a request act on something an earlier step returned.
        JsonElement body = context.responses().resolveDeep(requestJson.get("body"));
        String bodyJson = body == null || body.isJsonNull() ? "" : context.gson().toJson(body);

        switch (request.getMethod().toUpperCase()) {
            case "POST" -> builder.POST(HttpRequest.BodyPublishers.ofString(bodyJson));
            case "PUT" -> builder.PUT(HttpRequest.BodyPublishers.ofString(bodyJson));
            case "PATCH" -> builder.method("PATCH", HttpRequest.BodyPublishers.ofString(bodyJson));
            case "GET" -> builder.GET();
            case "DELETE" -> builder.DELETE();
            default -> throw new IllegalArgumentException(
                    "Unsupported HTTP method '" + request.getMethod()
                            + "'. Supported: GET, POST, PUT, PATCH, DELETE");
        }

        HttpResponse<String> response =
                context.httpClient().send(builder.build(), HttpResponse.BodyHandlers.ofString());
        context.responses().recordExchange(stepIndex, new HttpExchange(response.statusCode(), response.body()));
    }
}
