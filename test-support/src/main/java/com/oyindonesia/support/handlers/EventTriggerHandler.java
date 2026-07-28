package com.oyindonesia.support.handlers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.engine.TriggerHandler;
import com.oyindonesia.support.scenario.PublishDefinition;
import com.oyindonesia.support.scenario.StepDefinition;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.MessageProperties;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Publishes an event, for scenarios that test a consumer rather than an endpoint.
 *
 * <p>When the step names a {@code queue} the topology is declared first, so a
 * scenario can stand on its own without the suite pre-declaring bindings.</p>
 */
public class EventTriggerHandler implements TriggerHandler {

    @Override
    public String type() {
        return "event";
    }

    @Override
    public void trigger(StepDefinition step, int stepIndex, ExecutionContext context) throws Exception {
        JsonObject publishJson = step.section("publish");
        if (publishJson == null) {
            throw new IllegalArgumentException(
                    "Step '" + step.describe() + "' has type 'event' but no 'publish' block");
        }

        PublishDefinition publish = context.gson().fromJson(publishJson, PublishDefinition.class);
        if (publish.getExchange() == null) {
            throw new IllegalArgumentException(
                    "Step '" + step.describe() + "': publish requires an 'exchange'");
        }

        BuiltinExchangeType exchangeType;
        try {
            exchangeType = BuiltinExchangeType.valueOf(publish.getExchangeType().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Step '" + step.describe() + "': unknown exchangeType '" + publish.getExchangeType()
                            + "'. Supported: " + Arrays.toString(BuiltinExchangeType.values()), e);
        }

        JsonElement message = context.responses().resolveDeep(publishJson.get("message"));
        byte[] payload = context.gson().toJson(message).getBytes(StandardCharsets.UTF_8);

        try (Channel channel = context.connections().rabbitChannel()) {
            channel.exchangeDeclare(publish.getExchange(), exchangeType, true);

            if (publish.getQueue() != null) {
                channel.queueDeclare(publish.getQueue(), true, false, false, null);
                channel.queueBind(publish.getQueue(), publish.getExchange(), publish.getRoutingKey());
            }

            channel.basicPublish(
                    publish.getExchange(),
                    publish.getRoutingKey(),
                    MessageProperties.PERSISTENT_TEXT_PLAIN,
                    payload);
        }
    }
}
