package com.oyindonesia.repository;

import com.oyindonesia.model.Notification;

import java.sql.SQLException;

public interface NotificationRepository {

    Notification create(Long orderId, String message, String channel) throws SQLException;
}
