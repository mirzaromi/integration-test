package com.oyindonesia.repository;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.db.Database;
import com.oyindonesia.model.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;

@Singleton
public class JdbcNotificationRepository implements NotificationRepository {

    private static final Logger log = LoggerFactory.getLogger(JdbcNotificationRepository.class);

    @Inject
    public JdbcNotificationRepository() {
    }

    @Override
    public Notification create(Long orderId, String message, String channel) throws SQLException {
        log.debug("Inserting notification: orderId={}, channel={}", orderId, channel);
        String sql = """
                INSERT INTO notifications (order_id, message, channel)
                VALUES (?, ?, ?)
                RETURNING id, order_id, message, channel, created_at
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (orderId == null) {
                statement.setNull(1, Types.BIGINT);
            } else {
                statement.setLong(1, orderId);
            }
            statement.setString(2, message);
            statement.setString(3, channel);

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                Timestamp createdAt = resultSet.getTimestamp("created_at");
                Long storedOrderId = resultSet.getObject("order_id", Long.class);
                Notification notification = new Notification(
                        resultSet.getLong("id"),
                        storedOrderId,
                        resultSet.getString("message"),
                        resultSet.getString("channel"),
                        createdAt.toInstant()
                );
                log.debug("Notification inserted with id={}", notification.getId());
                return notification;
            }
        }
    }
}
