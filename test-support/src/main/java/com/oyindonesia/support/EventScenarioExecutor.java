package com.oyindonesia.support;

import com.google.gson.Gson;
import com.oyindonesia.support.scenario.DatabaseAssertionDefinition;
import com.oyindonesia.support.scenario.PublishDefinition;
import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.MessageProperties;
import org.awaitility.Awaitility;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Executes a test scenario of type "event":
 *  1. Declares the RabbitMQ exchange/queue/binding topology (if queue is specified).
 *  2. Publishes the message payload to the exchange.
 *  3. Polls the database using Awaitility until the expected row appears.
 */
public class EventScenarioExecutor {

    private final Gson gson = new Gson();

    public void execute(ScenarioDefinition scenario) throws Exception {
        PublishDefinition publish = scenario.getPublish();

        ConnectionFactory factory = buildRabbitFactory();

        // 1. Declare topology and publish the event
        try (Connection conn = factory.newConnection();
             Channel channel = conn.createChannel()) {

            // Declare exchange
            BuiltinExchangeType exchangeType = BuiltinExchangeType.valueOf(
                    publish.getExchangeType().toUpperCase());
            channel.exchangeDeclare(publish.getExchange(), exchangeType, true);

            // If a queue name is provided, declare and bind it
            if (publish.getQueue() != null) {
                channel.queueDeclare(publish.getQueue(), true, false, false, null);
                channel.queueBind(publish.getQueue(), publish.getExchange(), publish.getRoutingKey());
            }

            // Publish the message
            byte[] payload = gson.toJson(publish.getMessage()).getBytes(StandardCharsets.UTF_8);
            channel.basicPublish(
                    publish.getExchange(),
                    publish.getRoutingKey(),
                    MessageProperties.PERSISTENT_TEXT_PLAIN,
                    payload
            );
        }

        // 2. Assert database (with Awaitility for async consumer processing)
        if (scenario.getAssertions() != null && scenario.getAssertions().getDatabase() != null) {
            DatabaseAssertionDefinition dbAssertion = scenario.getAssertions().getDatabase();
            int await = dbAssertion.getAwaitSeconds() > 0 ? dbAssertion.getAwaitSeconds() : 15;

            Awaitility.await()
                    .atMost(Duration.ofSeconds(await))
                    .untilAsserted(() -> assertDatabase(dbAssertion));
        }
    }

    // -----------------------------------------------------------------------
    // Database assertion
    // -----------------------------------------------------------------------

    private void assertDatabase(DatabaseAssertionDefinition dbAssertion) throws Exception {
        List<Object> whereParams = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM ")
                .append(dbAssertion.getTable())
                .append(" WHERE ");

        Map<String, Object> where = dbAssertion.getWhere() != null
                ? dbAssertion.getWhere() : Collections.emptyMap();

        where.forEach((col, val) -> {
            sql.append(col).append(" = ? AND ");
            whereParams.add(val);
        });
        String query = sql.toString().replaceAll(" AND $", "");

        String dbUrl      = System.getProperty("DB_URL");
        String dbUser     = System.getProperty("DB_USER");
        String dbPassword = System.getProperty("DB_PASSWORD");

        try (java.sql.Connection conn = DriverManager.getConnection(dbUrl, dbUser, dbPassword);
             PreparedStatement ps = conn.prepareStatement(query)) {

            for (int i = 0; i < whereParams.size(); i++) {
                setSmartParameter(ps, i + 1, whereParams.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(),
                        "No row found in table '" + dbAssertion.getTable()
                                + "' matching WHERE: " + where);

                for (Map.Entry<String, Object> entry : dbAssertion.getMatch().entrySet()) {
                    Object expected = entry.getValue();
                    Object actual   = rs.getObject(entry.getKey());
                    assertValuesEqual(entry.getKey(), expected, actual);
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private void assertValuesEqual(String field, Object expected, Object actual) {
        try {
            BigDecimal exp = new BigDecimal(String.valueOf(expected)).stripTrailingZeros();
            BigDecimal act = new BigDecimal(String.valueOf(actual)).stripTrailingZeros();
            assertEquals(0, exp.compareTo(act),
                    "Field '" + field + "': expected " + expected + " but was " + actual);
        } catch (NumberFormatException e) {
            assertEquals(String.valueOf(expected), String.valueOf(actual),
                    "Field '" + field + "': expected '" + expected + "' but was '" + actual + "'");
        }
    }

    private void setSmartParameter(PreparedStatement ps, int index, Object value) throws Exception {
        if (value instanceof Double d && d == Math.floor(d) && !Double.isInfinite(d)) {
            ps.setLong(index, d.longValue());
        } else {
            ps.setObject(index, value);
        }
    }

    private ConnectionFactory buildRabbitFactory() {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(System.getProperty("RABBITMQ_HOST"));
        factory.setPort(Integer.parseInt(System.getProperty("RABBITMQ_PORT")));
        factory.setUsername(System.getProperty("RABBITMQ_USER"));
        factory.setPassword(System.getProperty("RABBITMQ_PASSWORD"));
        factory.setVirtualHost(System.getProperty("RABBITMQ_VHOST", "/"));
        return factory;
    }
}
