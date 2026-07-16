package com.oyindonesia.service;

import com.oyindonesia.model.CreateOrderRequest;
import com.oyindonesia.model.Order;

public interface OrderService {

    Order createOrder(CreateOrderRequest request);

    Order getOrder(long id);
}
