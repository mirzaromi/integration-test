package com.oyindonesia.support;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.oyindonesia.support.scenario.AssertionsDefinition;
import com.oyindonesia.support.scenario.DatabaseAssertionDefinition;
import com.oyindonesia.support.scenario.HttpAssertionDefinition;
import com.oyindonesia.support.scenario.RabbitMqAssertionDefinition;
import com.oyindonesia.support.scenario.RedisAssertionDefinition;
import com.oyindonesia.support.scenario.RequestDefinition;
import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.GetResponse;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Executes a test scenario of type "http":
 *  1. Sends an HTTP request.
 *  2. Asserts the HTTP response status and body.
 *  3. Asserts a database row (using $response.* placeholders).
 *  4. Asserts a RabbitMQ queue message (using $response.* placeholders).
 */
public class HttpScenarioExecutor {

    private final String baseUrl;
    private final HttpClient httpClient;
    private final Gson gson;

    public HttpScenarioExecutor(String baseUrl) {
        this.baseUrl = baseUrl;
        this.httpClient = HttpClient.newHttpClient();
        this.gson = new Gson();
    }

    public void execute(ScenarioDefinition scenario) throws Exception {
        RequestDefinition req = scenario.getRequest();

        // 1. Build HTTP request
        String bodyJson = req.getBody() != null ? gson.toJson(req.getBody()) : "";
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + req.getPath()));

        if (req.getHeaders() != null) {
            req.getHeaders().forEach(builder::header);
        }

        switch (req.getMethod().toUpperCase()) {
            case "POST" -> builder.POST(HttpRequest.BodyPublishers.ofString(bodyJson));
            case "PUT"  -> builder.PUT(HttpRequest.BodyPublishers.ofString(bodyJson));
            case "GET"  -> builder.GET();
            case "DELETE" -> builder.DELETE();
            default -> throw new IllegalArgumentException("Unsupported HTTP method: " + req.getMethod());
        }

        HttpResponse<String> response = httpClient.send(builder.build(),
                HttpResponse.BodyHandlers.ofString());

        // 2. Build response context for $response.* resolution
        Map<String, Object> responseCtx = ResponseContext.from(response.body());

        AssertionsDefinition assertions = scenario.getAssertions();
        if (assertions == null) return;

        // 3. Assert HTTP status and body
        if (assertions.getHttp() != null) {
            assertHttp(assertions.getHttp(), response, responseCtx);
        }

        // 4. Assert database row
        if (assertions.getDatabase() != null) {
            assertDatabase(assertions.getDatabase(), responseCtx);
        }

        // 5. Assert RabbitMQ message
        if (assertions.getRabbitmq() != null) {
            assertRabbitMq(assertions.getRabbitmq(), responseCtx);
        }

        // 6. Assert Redis cache
        if (assertions.getRedis() != null) {
            assertRedis(assertions.getRedis(), responseCtx);
        }
    }

    // -----------------------------------------------------------------------
    // HTTP assertion
    // -----------------------------------------------------------------------

    private void assertHttp(HttpAssertionDefinition httpAssertion,
                            HttpResponse<String> response,
                            Map<String, Object> responseCtx) {
        assertEquals(httpAssertion.getStatus(), response.statusCode(),
                "HTTP status mismatch – body: " + response.body());

        if (httpAssertion.getBody() == null) return;

        for (Map.Entry<String, Object> expected : httpAssertion.getBody().entrySet()) {
            Object actualVal = responseCtx.get(expected.getKey());
            Object expectedVal = ResponseContext.resolve(expected.getValue(), responseCtx);
            assertNotNull(actualVal,
                    "Response body missing field: " + expected.getKey());
            assertValuesEqual(expected.getKey(), expectedVal, actualVal);
        }
    }

    // -----------------------------------------------------------------------
    // Database assertion
    // -----------------------------------------------------------------------

    private void assertDatabase(DatabaseAssertionDefinition dbAssertion,
                                Map<String, Object> responseCtx) throws Exception {
        // Build WHERE clause
        List<Object> whereParams = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM ")
                .append(dbAssertion.getTable())
                .append(" WHERE ");

        dbAssertion.getWhere().forEach((col, val) -> {
            sql.append(col).append(" = ? AND ");
            whereParams.add(ResponseContext.resolve(val, responseCtx));
        });
        // Remove trailing " AND "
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
                                + "' matching WHERE: " + dbAssertion.getWhere());

                for (Map.Entry<String, Object> entry : dbAssertion.getMatch().entrySet()) {
                    Object expected = ResponseContext.resolve(entry.getValue(), responseCtx);
                    Object actual   = rs.getObject(entry.getKey());
                    assertValuesEqual(entry.getKey(), expected, actual);
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // RabbitMQ assertion
    // -----------------------------------------------------------------------

    private void assertRabbitMq(RabbitMqAssertionDefinition rabbitAssertion,
                                Map<String, Object> responseCtx) throws Exception {
        ConnectionFactory factory = buildRabbitFactory();
        try (Connection conn = factory.newConnection();
             Channel channel = conn.createChannel()) {

            GetResponse msg = channel.basicGet(rabbitAssertion.getQueue(), true);
            assertNotNull(msg, "Expected a message on queue: " + rabbitAssertion.getQueue());

            String msgBody = new String(msg.getBody(), StandardCharsets.UTF_8);
            Map<String, Object> actual = gson.fromJson(msgBody,
                    new com.google.gson.reflect.TypeToken<Map<String, Object>>() {}.getType());

            for (Map.Entry<String, Object> entry : rabbitAssertion.getMessage().entrySet()) {
                Object expected = ResponseContext.resolve(entry.getValue(), responseCtx);
                Object actualVal = actual.get(entry.getKey());
                assertNotNull(actualVal, "RabbitMQ message missing field: " + entry.getKey());
                assertValuesEqual(entry.getKey(), expected, actualVal);
            }
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    /**
     * Smart numeric comparison: treats Gson's Double (e.g. 2.0) and SQL Integer (e.g. 2)
     * as equal by comparing via BigDecimal.
     */
    private void assertValuesEqual(String field, Object expected, Object actual) {
        try {
            BigDecimal exp = new BigDecimal(String.valueOf(expected)).stripTrailingZeros();
            BigDecimal act = new BigDecimal(String.valueOf(actual)).stripTrailingZeros();
            assertEquals(0, exp.compareTo(act),
                    "Field '" + field + "': expected " + expected + " but was " + actual);
        } catch (NumberFormatException e) {
            // Not numeric — fall back to string comparison
            assertEquals(String.valueOf(expected), String.valueOf(actual),
                    "Field '" + field + "': expected '" + expected + "' but was '" + actual + "'");
        }
    }

    /**
     * Converts Gson Double values (e.g. 42.0) to Long when they are whole numbers,
     * so JDBC can match them against BIGINT columns correctly.
     */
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

    private void assertRedis(RedisAssertionDefinition redisAssertion,
                             Map<String, Object> responseCtx) throws Exception {
        String redisHost = System.getProperty("REDIS_HOST");
        String redisPortStr = System.getProperty("REDIS_PORT");
        if (redisHost == null || redisPortStr == null) {
            throw new IllegalStateException("Redis environment not initialized (REDIS_HOST/REDIS_PORT properties are missing)");
        }
        int redisPort = Integer.parseInt(redisPortStr);

        try (redis.clients.jedis.JedisPooled jedisClient = new redis.clients.jedis.JedisPooled(redisHost, redisPort)) {
            String resolvedKey = ResponseContext.resolveTemplate(redisAssertion.getKey(), responseCtx);
            String cachedVal = jedisClient.get(resolvedKey);
            assertNotNull(cachedVal, "Expected Redis key to exist: " + resolvedKey);

            Map<String, Object> actual = gson.fromJson(cachedVal,
                    new com.google.gson.reflect.TypeToken<Map<String, Object>>() {}.getType());

            for (Map.Entry<String, Object> entry : redisAssertion.getMatch().entrySet()) {
                Object expected = ResponseContext.resolve(entry.getValue(), responseCtx);
                Object actualVal = actual.get(entry.getKey());
                assertNotNull(actualVal, "Redis cached message missing field: " + entry.getKey());
                assertValuesEqual(entry.getKey(), expected, actualVal);
            }
        }
    }
}
