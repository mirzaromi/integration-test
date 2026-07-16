package com.oyindonesia.repository;

import com.oyindonesia.model.Order;

import java.sql.SQLException;

public interface OrderRepository {

    Order create(String customerName, String item, int quantity) throws SQLException;

    Order findById(long id) throws SQLException;
}
