package com.oyindonesia.support.env;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Resolved coordinates of the infrastructure a scenario runs against.
 *
 * <p>This is the seam that lets the same scenario JSON run in different places.
 * Values are resolved per key in this order, first hit wins:</p>
 *
 * <ol>
 *   <li>System property — how {@code IntegrationTestEnvironment} publishes
 *       Testcontainers coordinates during a local/CI test run.</li>
 *   <li>Environment variable — how a CI job or shell points the suite at a
 *       deployed environment.</li>
 *   <li>A properties file named by the {@code scenario.env.file} system property
 *       or {@code SCENARIO_ENV_FILE} environment variable.</li>
 *   <li>The built-in default, where one exists.</li>
 * </ol>
 *
 * <p>Nothing here knows about Testcontainers. A scenario suite can therefore be
 * pointed at staging with {@code -Dscenario.env.file=env/staging.properties} and
 * no code change.</p>
 */
public final class ScenarioEnvironment {

    public static final String BASE_URL = "SCENARIO_BASE_URL";
    public static final String DB_URL = "DB_URL";
    public static final String DB_USER = "DB_USER";
    public static final String DB_PASSWORD = "DB_PASSWORD";
    public static final String REDIS_HOST = "REDIS_HOST";
    public static final String REDIS_PORT = "REDIS_PORT";
    public static final String RABBITMQ_HOST = "RABBITMQ_HOST";
    public static final String RABBITMQ_PORT = "RABBITMQ_PORT";
    public static final String RABBITMQ_USER = "RABBITMQ_USER";
    public static final String RABBITMQ_PASSWORD = "RABBITMQ_PASSWORD";
    public static final String RABBITMQ_VHOST = "RABBITMQ_VHOST";

    /** Default retry budget for assertions that observe asynchronous side effects. */
    public static final String AWAIT_SECONDS = "SCENARIO_AWAIT_SECONDS";
    public static final String POLL_MILLIS = "SCENARIO_POLL_MILLIS";

    private static final String ENV_FILE_PROPERTY = "scenario.env.file";
    private static final String ENV_FILE_VARIABLE = "SCENARIO_ENV_FILE";

    private final Map<String, String> overrides;
    private final Properties fileProperties;
    private final boolean ambient;

    private ScenarioEnvironment(Map<String, String> overrides, Properties fileProperties, boolean ambient) {
        this.overrides = overrides;
        this.fileProperties = fileProperties;
        this.ambient = ambient;
    }

    /**
     * Resolves configuration from system properties, environment variables and an
     * optional properties file. This is the constructor the Testcontainers-backed
     * base classes end up using, because they publish their coordinates as system
     * properties before any scenario runs.
     *
     * @param baseUrl HTTP base URL of the service under test; may be {@code null}
     *                for suites that only exercise events, and is overridden by an
     *                explicitly configured {@code SCENARIO_BASE_URL}.
     */
    public static ScenarioEnvironment fromAmbient(String baseUrl) {
        Map<String, String> overrides = new HashMap<>();
        if (baseUrl != null && !baseUrl.isBlank()) {
            overrides.put(BASE_URL, baseUrl);
        }
        return new ScenarioEnvironment(overrides, loadEnvFile(), true);
    }

    /** Starts a fully explicit environment, for callers that do not want ambient lookup. */
    public static Builder builder() {
        return new Builder();
    }

    // -----------------------------------------------------------------------
    // Typed accessors
    // -----------------------------------------------------------------------

    public String baseUrl() {
        return get(BASE_URL, null);
    }

    public String requireBaseUrl() {
        String value = baseUrl();
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "This scenario performs an HTTP request but no base URL is configured. "
                            + "Pass one to the ScenarioExecutor constructor, or set " + BASE_URL + ".");
        }
        return value;
    }

    public String dbUrl() { return require(DB_URL); }

    public String dbUser() { return get(DB_USER, "app"); }

    public String dbPassword() { return get(DB_PASSWORD, "app"); }

    public String redisHost() { return require(REDIS_HOST); }

    public int redisPort() { return intValue(REDIS_PORT, 6379); }

    public String rabbitHost() { return require(RABBITMQ_HOST); }

    public int rabbitPort() { return intValue(RABBITMQ_PORT, 5672); }

    public String rabbitUser() { return get(RABBITMQ_USER, "guest"); }

    public String rabbitPassword() { return get(RABBITMQ_PASSWORD, "guest"); }

    public String rabbitVhost() { return get(RABBITMQ_VHOST, "/"); }

    /** Retry budget applied to assertions that do not declare their own. */
    public int defaultAwaitSeconds() { return intValue(AWAIT_SECONDS, 5); }

    /** Interval between assertion retries. */
    public long pollIntervalMillis() { return intValue(POLL_MILLIS, 100); }

    // -----------------------------------------------------------------------
    // Resolution
    // -----------------------------------------------------------------------

    /**
     * Resolves a key, or returns {@code defaultValue} when it is configured nowhere.
     */
    public String get(String key, String defaultValue) {
        String override = overrides.get(key);
        if (isPresent(override)) {
            return override;
        }
        if (!ambient) {
            return defaultValue;
        }
        String systemProperty = System.getProperty(key);
        if (isPresent(systemProperty)) {
            return systemProperty;
        }
        String environmentVariable = System.getenv(key);
        if (isPresent(environmentVariable)) {
            return environmentVariable;
        }
        String fromFile = fileProperties.getProperty(key);
        return isPresent(fromFile) ? fromFile : defaultValue;
    }

    /**
     * Resolves a key that has no sensible default, failing with a message that says
     * how to supply it rather than surfacing a downstream NullPointerException.
     */
    public String require(String key) {
        String value = get(key, null);
        if (!isPresent(value)) {
            throw new IllegalStateException(
                    "Missing required scenario configuration '" + key + "'. Supply it as a system property, "
                            + "an environment variable, or an entry in the file named by '"
                            + ENV_FILE_PROPERTY + "'/'" + ENV_FILE_VARIABLE + "'.");
        }
        return value;
    }

    private int intValue(String key, int defaultValue) {
        String raw = get(key, null);
        if (!isPresent(raw)) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException(
                    "Scenario configuration '" + key + "' must be an integer but was '" + raw + "'", e);
        }
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    private static Properties loadEnvFile() {
        Properties properties = new Properties();
        String location = System.getProperty(ENV_FILE_PROPERTY);
        if (!isPresent(location)) {
            location = System.getenv(ENV_FILE_VARIABLE);
        }
        if (!isPresent(location)) {
            return properties;
        }

        Path path = Path.of(location);
        try {
            if (Files.exists(path)) {
                try (InputStream is = Files.newInputStream(path)) {
                    properties.load(is);
                }
                return properties;
            }
            // Fall back to the classpath so environment profiles can be packaged with the suite.
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            try (InputStream is = cl.getResourceAsStream(location)) {
                if (is == null) {
                    throw new IllegalStateException(
                            "Scenario environment file not found on disk or classpath: " + location);
                }
                properties.load(is);
            }
            return properties;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read scenario environment file: " + location, e);
        }
    }

    // -----------------------------------------------------------------------
    // Builder
    // -----------------------------------------------------------------------

    public static final class Builder {

        private final Map<String, String> values = new HashMap<>();

        public Builder set(String key, String value) {
            values.put(key, value);
            return this;
        }

        public Builder baseUrl(String value) { return set(BASE_URL, value); }

        public Builder database(String url, String user, String password) {
            return set(DB_URL, url).set(DB_USER, user).set(DB_PASSWORD, password);
        }

        public Builder redis(String host, int port) {
            return set(REDIS_HOST, host).set(REDIS_PORT, String.valueOf(port));
        }

        public Builder rabbitMq(String host, int port, String user, String password, String vhost) {
            return set(RABBITMQ_HOST, host)
                    .set(RABBITMQ_PORT, String.valueOf(port))
                    .set(RABBITMQ_USER, user)
                    .set(RABBITMQ_PASSWORD, password)
                    .set(RABBITMQ_VHOST, vhost);
        }

        public Builder awaitSeconds(int seconds) { return set(AWAIT_SECONDS, String.valueOf(seconds)); }

        /**
         * Builds an environment that consults only the explicitly supplied values.
         * System properties and environment variables are ignored, which keeps unit
         * tests of the engine itself hermetic.
         */
        public ScenarioEnvironment build() {
            return new ScenarioEnvironment(new HashMap<>(values), new Properties(), false);
        }

        /** Builds an environment that falls back to ambient lookup for anything not set here. */
        public ScenarioEnvironment buildWithAmbientFallback() {
            return new ScenarioEnvironment(new HashMap<>(values), loadEnvFile(), true);
        }
    }
}
