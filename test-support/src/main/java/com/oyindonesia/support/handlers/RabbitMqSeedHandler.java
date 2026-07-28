package com.oyindonesia.support.handlers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.engine.SeedHandler;
import com.oyindonesia.support.scenario.RabbitMqSeedDefinition;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.MessageProperties;

import java.nio.charset.StandardCharsets;

/** Publishes a message before a step, to put a queue in a known state. */
public class RabbitMqSeedHandler implements SeedHandler {

    @Override
    public String key() {
        return "rabbitmq";
    }

    @Override
    public void seed(JsonObject config, ExecutionContext context) throws Exception {
        RabbitMqSeedDefinition definition = context.gson().fromJson(config, RabbitMqSeedDefinition.class);
        if (definition.getExchange() == null) {
            throw new IllegalArgumentException("RabbitMQ seed requires an 'exchange'");
        }

        JsonElement message = context.responses().resolveDeep(config.get("message"));
        byte[] payload = context.gson().toJson(message).getBytes(StandardCharsets.UTF_8);

        try (Channel channel = context.connections().rabbitChannel()) {
            channel.basicPublish(
                    definition.getExchange(),
                    definition.getRoutingKey(),
                    MessageProperties.PERSISTENT_TEXT_PLAIN,
                    payload);
        }
    }
}
