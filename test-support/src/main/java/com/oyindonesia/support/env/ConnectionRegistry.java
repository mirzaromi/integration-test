package com.oyindonesia.support.env;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.ConnectionFactory;
import redis.clients.jedis.JedisPooled;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.TimeoutException;

/**
 * Owns the infrastructure clients a scenario needs, creating each one lazily and
 * reusing it for the rest of the run.
 *
 * <p>Before this existed every seed and every assertion opened its own AMQP
 * connection and its own Redis client, which meant a four-assertion step paid for
 * four TCP handshakes it did not need. AMQP connections and Jedis clients are the
 * expensive ones, so those are cached for the lifetime of the registry; AMQP
 * channels are cheap and are created per operation, which is the shape the RabbitMQ
 * client library expects.</p>
 *
 * <p>JDBC connections are still handed out per call. That is deliberate — a shared
 * connection would let a failed seed leave a broken transaction visible to the next
 * step. This class is the single place to introduce a real pool later without
 * touching any handler.</p>
 */
public final class ConnectionRegistry implements AutoCloseable {

    private final ScenarioEnvironment environment;

    private JedisPooled redisClient;
    private com.rabbitmq.client.Connection rabbitConnection;

    public ConnectionRegistry(ScenarioEnvironment environment) {
        this.environment = environment;
    }

    public ScenarioEnvironment environment() {
        return environment;
    }

    /** Opens a new JDBC connection. Callers must close it, ideally via try-with-resources. */
    public Connection jdbc() throws SQLException {
        return DriverManager.getConnection(
                environment.dbUrl(), environment.dbUser(), environment.dbPassword());
    }

    /** Returns the shared Redis client, connecting on first use. */
    public JedisPooled redis() {
        if (redisClient == null) {
            redisClient = new JedisPooled(environment.redisHost(), environment.redisPort());
        }
        return redisClient;
    }

    /**
     * Opens a channel on the shared AMQP connection. Channels are not thread-safe and
     * are cheap to create, so callers should close the returned channel when done.
     */
    public Channel rabbitChannel() throws IOException, TimeoutException {
        if (rabbitConnection == null || !rabbitConnection.isOpen()) {
            ConnectionFactory factory = new ConnectionFactory();
            factory.setHost(environment.rabbitHost());
            factory.setPort(environment.rabbitPort());
            factory.setUsername(environment.rabbitUser());
            factory.setPassword(environment.rabbitPassword());
            factory.setVirtualHost(environment.rabbitVhost());
            rabbitConnection = factory.newConnection();
        }
        return rabbitConnection.createChannel();
    }

    @Override
    public void close() {
        if (redisClient != null) {
            try {
                redisClient.close();
            } catch (Exception ignored) {
                // Closing a test client must never mask the assertion failure that came before it.
            }
            redisClient = null;
        }
        if (rabbitConnection != null) {
            try {
                if (rabbitConnection.isOpen()) {
                    rabbitConnection.close();
                }
            } catch (IOException ignored) {
                // Same reasoning as above.
            }
            rabbitConnection = null;
        }
    }
}
