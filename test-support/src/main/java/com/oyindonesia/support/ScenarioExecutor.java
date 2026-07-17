package com.oyindonesia.support;

import com.google.gson.Gson;
import com.oyindonesia.support.scenario.AssertionsDefinition;
import com.oyindonesia.support.scenario.DatabaseAssertionDefinition;
import com.oyindonesia.support.scenario.DatabaseSeedDefinition;
import com.oyindonesia.support.scenario.HttpAssertionDefinition;
import com.oyindonesia.support.scenario.PublishDefinition;
import com.oyindonesia.support.scenario.RabbitMqAssertionDefinition;
import com.oyindonesia.support.scenario.RabbitMqSeedDefinition;
import com.oyindonesia.support.scenario.RedisAssertionDefinition;
import com.oyindonesia.support.scenario.RedisSeedDefinition;
import com.oyindonesia.support.scenario.RequestDefinition;
import com.oyindonesia.support.scenario.ScenarioDefinition;
import com.oyindonesia.support.scenario.SeedDefinition;
import com.oyindonesia.support.scenario.StepDefinition;
import com.rabbitmq.client.BuiltinExchangeType;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.GetResponse;
import com.rabbitmq.client.MessageProperties;
import org.awaitility.Awaitility;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ScenarioExecutor {

    private final String baseUrl;
    private final HttpClient httpClient;
    private final Gson gson;

    public ScenarioExecutor(String baseUrl) {
        this.baseUrl = baseUrl;
        this.httpClient = HttpClient.newHttpClient();
        this.gson = new Gson();
    }

    public void execute(ScenarioDefinition scenario) throws Exception {
        ResponseContext responseCtx = new ResponseContext();
        List<StepDefinition> steps = scenario.getSteps();

        if (steps == null || steps.isEmpty()) {
            return;
        }

        for (int i = 0; i < steps.size(); i++) {
            StepDefinition step = steps.get(i);
            String stepName = step.getName() != null ? step.getName() : "Step " + i;

            try {
                // 1. Seeding
                if (step.getSeed() != null) {
                    executeSeed(step.getSeed(), responseCtx);
                }

                // 2. Trigger (HTTP or Event)
                if ("http".equalsIgnoreCase(step.getType())) {
                    executeHttpTrigger(i, step.getRequest(), responseCtx);
                } else if ("event".equalsIgnoreCase(step.getType())) {
                    executeEventTrigger(step.getPublish());
                } else {
                    throw new IllegalArgumentException("Unsupported step type: " + step.getType());
                }

                // 3. Assertions
                if (step.getAssertions() != null) {
                    executeAssertions(step.getAssertions(), responseCtx);
                }

            } catch (AssertionError | Exception e) {
                String msg = String.format("Scenario Failed: [%s] -> Step [%s] -> %s",
                        scenario.getDescription(), stepName, e.getMessage());
                throw new ScenarioExecutionException(msg, e);
            }
        }
    }

    private void executeSeed(SeedDefinition seed, ResponseContext responseCtx) throws Exception {
        if (seed.getDatabase() != null) {
            DatabaseSeedDefinition dbSeed = seed.getDatabase();
            StringBuilder sql = new StringBuilder("INSERT INTO ").append(dbSeed.getTable()).append(" (");
            StringBuilder values = new StringBuilder("VALUES (");
            List<Object> params = new ArrayList<>();

            for (Map.Entry<String, Object> entry : dbSeed.getData().entrySet()) {
                sql.append(entry.getKey()).append(", ");
                values.append("?, ");
                params.add(responseCtx.resolve(entry.getValue()));
            }

            // Remove trailing commas
            String query = sql.substring(0, sql.length() - 2) + ") " + values.substring(0, values.length() - 2) + ")";

            try (java.sql.Connection conn = DriverManager.getConnection(System.getProperty("DB_URL"), System.getProperty("DB_USER"), System.getProperty("DB_PASSWORD"));
                 PreparedStatement ps = conn.prepareStatement(query)) {
                for (int i = 0; i < params.size(); i++) {
                    AssertionUtils.setSmartParameter(ps, i + 1, params.get(i));
                }
                ps.executeUpdate();
            }
        }

        if (seed.getRedis() != null) {
            RedisSeedDefinition redisSeed = seed.getRedis();
            String key = responseCtx.resolveTemplate(redisSeed.getKey());
            String value = gson.toJson(redisSeed.getValue());

            try (redis.clients.jedis.JedisPooled jedisClient = new redis.clients.jedis.JedisPooled(System.getProperty("REDIS_HOST"), Integer.parseInt(System.getProperty("REDIS_PORT")))) {
                jedisClient.set(key, value);
            }
        }

        if (seed.getRabbitmq() != null) {
            RabbitMqSeedDefinition rabbitSeed = seed.getRabbitmq();
            try (Connection conn = buildRabbitFactory().newConnection(); Channel channel = conn.createChannel()) {
                byte[] payload = gson.toJson(rabbitSeed.getMessage()).getBytes(StandardCharsets.UTF_8);
                channel.basicPublish(rabbitSeed.getExchange(), rabbitSeed.getRoutingKey(), MessageProperties.PERSISTENT_TEXT_PLAIN, payload);
            }
        }
    }

    private void executeHttpTrigger(int stepIndex, RequestDefinition req, ResponseContext responseCtx) throws Exception {
        if (req == null) throw new IllegalArgumentException("HTTP step requires 'request' definition");

        String bodyJson = req.getBody() != null ? gson.toJson(req.getBody()) : "";
        HttpRequest.Builder builder = HttpRequest.newBuilder().uri(URI.create(baseUrl + responseCtx.resolveTemplate(req.getPath())));

        if (req.getHeaders() != null) {
            req.getHeaders().forEach(builder::header);
        }

        switch (req.getMethod().toUpperCase()) {
            case "POST" -> builder.POST(HttpRequest.BodyPublishers.ofString(bodyJson));
            case "PUT" -> builder.PUT(HttpRequest.BodyPublishers.ofString(bodyJson));
            case "GET" -> builder.GET();
            case "DELETE" -> builder.DELETE();
            default -> throw new IllegalArgumentException("Unsupported HTTP method: " + req.getMethod());
        }

        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        responseCtx.addResponse(stepIndex, response.body());
        
        // Save status to a threadlocal or directly to context if we want to assert status, but ResponseContext currently stores the body JSON.
        // Actually, we can store status in a separate map if needed, but for now we'll pass response status down somehow. 
        // Oh wait, assertions are handled step-by-step. Let's just store the full response in an instance variable for the assertions to use.
        this.lastHttpResponse = response; 
    }

    private HttpResponse<String> lastHttpResponse;

    private void executeEventTrigger(PublishDefinition publish) throws Exception {
        if (publish == null) throw new IllegalArgumentException("Event step requires 'publish' definition");

        try (Connection conn = buildRabbitFactory().newConnection(); Channel channel = conn.createChannel()) {
            BuiltinExchangeType exchangeType = BuiltinExchangeType.valueOf(publish.getExchangeType().toUpperCase());
            channel.exchangeDeclare(publish.getExchange(), exchangeType, true);

            if (publish.getQueue() != null) {
                channel.queueDeclare(publish.getQueue(), true, false, false, null);
                channel.queueBind(publish.getQueue(), publish.getExchange(), publish.getRoutingKey());
            }

            byte[] payload = gson.toJson(publish.getMessage()).getBytes(StandardCharsets.UTF_8);
            channel.basicPublish(publish.getExchange(), publish.getRoutingKey(), MessageProperties.PERSISTENT_TEXT_PLAIN, payload);
        }
    }

    private void executeAssertions(AssertionsDefinition assertions, ResponseContext responseCtx) throws Exception {
        if (assertions.getHttp() != null) {
            assertHttp(assertions.getHttp(), responseCtx);
        }
        if (assertions.getDatabase() != null) {
            DatabaseAssertionDefinition dbAssertion = assertions.getDatabase();
            int await = dbAssertion.getAwaitSeconds() > 0 ? dbAssertion.getAwaitSeconds() : 15;
            if (await > 0 && dbAssertion.getAwaitSeconds() > 0) { // If explicitly asking for wait
                Awaitility.await().atMost(Duration.ofSeconds(await)).untilAsserted(() -> assertDatabase(dbAssertion, responseCtx));
            } else {
                assertDatabase(dbAssertion, responseCtx);
            }
        }
        if (assertions.getRabbitmq() != null) {
            assertRabbitMq(assertions.getRabbitmq(), responseCtx);
        }
        if (assertions.getRedis() != null) {
            assertRedis(assertions.getRedis(), responseCtx);
        }
    }

    private void assertHttp(HttpAssertionDefinition httpAssertion, ResponseContext responseCtx) {
        if (lastHttpResponse == null) throw new IllegalStateException("HTTP assertion found but no HTTP request was made in this step");
        assertEquals(httpAssertion.getStatus(), lastHttpResponse.statusCode(), "[HTTP] Status mismatch – body: " + lastHttpResponse.body());

        if (httpAssertion.getBody() == null) return;

        Map<String, Object> actualBody = gson.fromJson(lastHttpResponse.body(), new com.google.gson.reflect.TypeToken<Map<String, Object>>() {}.getType());

        for (Map.Entry<String, Object> expected : httpAssertion.getBody().entrySet()) {
            Object actualVal = actualBody.get(expected.getKey());
            Object expectedVal = responseCtx.resolve(expected.getValue());
            if (!"$IGNORE".equals(expectedVal)) {
                assertNotNull(actualVal, "[HTTP] Response body missing field: " + expected.getKey());
            }
            AssertionUtils.assertValuesEqual(expected.getKey(), expectedVal, actualVal);
        }
    }

    private void assertDatabase(DatabaseAssertionDefinition dbAssertion, ResponseContext responseCtx) throws Exception {
        List<Object> whereParams = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM ").append(dbAssertion.getTable()).append(" WHERE ");

        Map<String, Object> where = dbAssertion.getWhere() != null ? dbAssertion.getWhere() : Collections.emptyMap();
        where.forEach((col, val) -> {
            sql.append(col).append(" = ? AND ");
            whereParams.add(responseCtx.resolve(val));
        });
        String query = sql.toString().replaceAll(" AND $", "");

        try (java.sql.Connection conn = DriverManager.getConnection(System.getProperty("DB_URL"), System.getProperty("DB_USER"), System.getProperty("DB_PASSWORD"));
             PreparedStatement ps = conn.prepareStatement(query)) {

            for (int i = 0; i < whereParams.size(); i++) {
                AssertionUtils.setSmartParameter(ps, i + 1, whereParams.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), "[Database] No row found in table '" + dbAssertion.getTable() + "' matching WHERE: " + where);
                for (Map.Entry<String, Object> entry : dbAssertion.getMatch().entrySet()) {
                    Object expected = responseCtx.resolve(entry.getValue());
                    Object actual = rs.getObject(entry.getKey());
                    AssertionUtils.assertValuesEqual(entry.getKey(), expected, actual);
                }
            }
        }
    }

    private void assertRabbitMq(RabbitMqAssertionDefinition rabbitAssertion, ResponseContext responseCtx) throws Exception {
        try (Connection conn = buildRabbitFactory().newConnection(); Channel channel = conn.createChannel()) {
            GetResponse msg = channel.basicGet(rabbitAssertion.getQueue(), true);
            assertNotNull(msg, "[RabbitMQ] Expected a message on queue: " + rabbitAssertion.getQueue());

            String msgBody = new String(msg.getBody(), StandardCharsets.UTF_8);
            Map<String, Object> actual = gson.fromJson(msgBody, new com.google.gson.reflect.TypeToken<Map<String, Object>>() {}.getType());

            for (Map.Entry<String, Object> entry : rabbitAssertion.getMessage().entrySet()) {
                Object expected = responseCtx.resolve(entry.getValue());
                Object actualVal = actual.get(entry.getKey());
                if (!"$IGNORE".equals(expected)) {
                    assertNotNull(actualVal, "[RabbitMQ] Message missing field: " + entry.getKey());
                }
                AssertionUtils.assertValuesEqual(entry.getKey(), expected, actualVal);
            }
        }
    }

    private void assertRedis(RedisAssertionDefinition redisAssertion, ResponseContext responseCtx) throws Exception {
        String resolvedKey = responseCtx.resolveTemplate(redisAssertion.getKey());
        try (redis.clients.jedis.JedisPooled jedisClient = new redis.clients.jedis.JedisPooled(System.getProperty("REDIS_HOST"), Integer.parseInt(System.getProperty("REDIS_PORT")))) {
            String cachedVal = jedisClient.get(resolvedKey);
            assertNotNull(cachedVal, "[Redis] Expected key to exist: " + resolvedKey);

            Map<String, Object> actual = gson.fromJson(cachedVal, new com.google.gson.reflect.TypeToken<Map<String, Object>>() {}.getType());
            for (Map.Entry<String, Object> entry : redisAssertion.getMatch().entrySet()) {
                Object expected = responseCtx.resolve(entry.getValue());
                Object actualVal = actual.get(entry.getKey());
                if (!"$IGNORE".equals(expected)) {
                    assertNotNull(actualVal, "[Redis] Cached message missing field: " + entry.getKey());
                }
                AssertionUtils.assertValuesEqual(entry.getKey(), expected, actualVal);
            }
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
