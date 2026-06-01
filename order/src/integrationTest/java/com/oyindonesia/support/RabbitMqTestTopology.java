package com.oyindonesia.support;

import com.oyindonesia.messaging.RabbitMqConfig;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;

import java.io.IOException;

public final class RabbitMqTestTopology {

    private RabbitMqTestTopology() {
    }

    public static void declare(Channel channel) throws IOException {
        channel.exchangeDeclare(RabbitMqConfig.ORDER_EXCHANGE, BuiltinExchangeType.DIRECT, true);
        channel.queueDeclare(RabbitMqConfig.ORDER_CREATED_QUEUE, true, false, false, null);
        channel.queueBind(
                RabbitMqConfig.ORDER_CREATED_QUEUE,
                RabbitMqConfig.ORDER_EXCHANGE,
                RabbitMqConfig.ORDER_CREATED_ROUTING_KEY
        );
    }

    public static void purgeQueue(Channel channel) throws IOException {
        channel.queuePurge(RabbitMqConfig.ORDER_CREATED_QUEUE);
    }
}
