package com.oyindonesia.repository;

import com.google.inject.Inject;
import com.google.inject.Singleton;
import com.oyindonesia.db.Database;
import com.oyindonesia.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

@Singleton
public class JdbcOrderRepository implements OrderRepository {

    private static final Logger log = LoggerFactory.getLogger(JdbcOrderRepository.class);

    @Inject
    public JdbcOrderRepository() {
    }

    @Override
    public Order create(String customerName, String item, int quantity) throws SQLException {
        log.debug("Inserting order: customer={}, item={}, quantity={}", customerName, item, quantity);
        String sql = """
                INSERT INTO orders (customer_name, item, quantity)
                VALUES (?, ?, ?)
                RETURNING id, customer_name, item, quantity, created_at
                """;

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, customerName);
            statement.setString(2, item);
            statement.setInt(3, quantity);

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                Timestamp createdAt = resultSet.getTimestamp("created_at");
                Order order = new Order(
                        resultSet.getLong("id"),
                        resultSet.getString("customer_name"),
                        resultSet.getString("item"),
                        resultSet.getInt("quantity"),
                        createdAt.toInstant()
                );
                log.debug("Order inserted with id={}", order.getId());
                return order;
            }
        }
    }

    @Override
    public Order findById(long id) throws SQLException {
        log.debug("Querying order by id={}", id);
        String sql = "SELECT id, customer_name, item, quantity, created_at FROM orders WHERE id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    Timestamp createdAt = resultSet.getTimestamp("created_at");
                    return new Order(
                            resultSet.getLong("id"),
                            resultSet.getString("customer_name"),
                            resultSet.getString("item"),
                            resultSet.getInt("quantity"),
                            createdAt.toInstant()
                    );
                }
                return null;
            }
        }
    }
}
