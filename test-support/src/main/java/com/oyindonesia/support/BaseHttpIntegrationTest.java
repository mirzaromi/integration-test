package com.oyindonesia.support;

import com.google.inject.Injector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import spark.Spark;

import java.net.ServerSocket;

/**
 * Extension of {@link BaseIntegrationTest} for services that expose an HTTP API.
 *
 * Responsibilities (on top of the base class):
 * - Selects a random free port and starts the Spark/Jetty web server.
 * - Calls the {@link #beforeServerStart()} hook so subclasses can run DB migration
 *   and topology declarations before the server comes up.
 * - Calls {@link #registerRoutes(Injector)} so each service registers its own controllers.
 * - Stops the server cleanly after all tests finish.
 *
 * Template-method contract for subclasses:
 * <pre>
 *   &#64;Override
 *   protected void beforeServerStart() throws Exception {
 *       initializeEnvironment("order_db");
 *       Database.migrate();
 *   }
 *
 *   &#64;Override
 *   protected Injector createInjector() {
 *       return Guice.createInjector(new AppModule());
 *   }
 *
 *   &#64;Override
 *   protected void registerRoutes(Injector injector) {
 *       injector.getInstance(OrderController.class).registerRoutes();
 *   }
 * </pre>
 */
public abstract class BaseHttpIntegrationTest extends BaseIntegrationTest {

    private String baseUrl;
    private Injector injector;

    // -----------------------------------------------------------------------
    // Template-method hooks — override in concrete test class
    // -----------------------------------------------------------------------

    /**
     * Called before the Spark server starts.
     * Use this to run DB migration, declare RabbitMQ topology, etc.
     */
    protected void beforeServerStart() throws Exception {
        // default: no-op
    }

    /** Creates the Guice injector for the service under test. */
    protected abstract Injector createInjector();

    /** Registers all HTTP routes using the given injector. */
    protected abstract void registerRoutes(Injector injector);

    /**
     * Called just before the Spark server is stopped.
     * Override to close resources that must be released before shutdown
     * (e.g. RabbitMQ publisher connections).
     */
    protected void onServerStop(Injector injector) {
        // default: no-op
    }

    // -----------------------------------------------------------------------
    // JUnit lifecycle
    // -----------------------------------------------------------------------

    @BeforeAll
    void startServer() throws Exception {
        // 1. Let subclass set up DB + topology first
        beforeServerStart();

        // 2. Pick a random free port
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        this.baseUrl = "http://localhost:" + port;

        // 3. Boot Spark and register routes
        Spark.port(port);
        this.injector = createInjector();
        registerRoutes(this.injector);
        Spark.awaitInitialization();
    }

    @AfterAll
    void stopServer() {
        onServerStop(injector);
        Spark.stop();
        Spark.awaitStop();
    }

    // -----------------------------------------------------------------------
    // Accessors for subclasses and executors
    // -----------------------------------------------------------------------

    protected String getBaseUrl() { return baseUrl; }
    protected Injector getInjector() { return injector; }
}
