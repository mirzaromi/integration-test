package com.oyindonesia.support.handlers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.engine.SeedHandler;
import com.oyindonesia.support.scenario.RedisSeedDefinition;

/** Writes a JSON value into the cache before a step, optionally with an expiry. */
public class RedisSeedHandler implements SeedHandler {

    @Override
    public String key() {
        return "redis";
    }

    @Override
    public void seed(JsonObject config, ExecutionContext context) {
        RedisSeedDefinition definition = context.gson().fromJson(config, RedisSeedDefinition.class);
        if (definition.getKey() == null || definition.getKey().isBlank()) {
            throw new IllegalArgumentException("Redis seed requires a 'key'");
        }

        String key = context.responses().resolveTemplate(definition.getKey());
        JsonElement value = context.responses().resolveDeep(config.get("value"));
        String payload = context.gson().toJson(value);

        Integer ttlSeconds = definition.getTtlSeconds();
        if (ttlSeconds != null && ttlSeconds > 0) {
            context.connections().redis().setex(key, ttlSeconds, payload);
        } else {
            context.connections().redis().set(key, payload);
        }
    }
}
