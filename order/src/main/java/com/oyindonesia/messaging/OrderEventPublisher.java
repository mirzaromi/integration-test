package com.oyindonesia.messaging;

import com.oyindonesia.model.Order;

public interface OrderEventPublisher {

    void publishOrderCreated(Order order);
}
