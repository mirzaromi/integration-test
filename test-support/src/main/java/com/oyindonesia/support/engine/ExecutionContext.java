package com.oyindonesia.support.engine;

import com.google.gson.Gson;
import com.oyindonesia.support.ResponseContext;
import com.oyindonesia.support.env.ConnectionRegistry;
import com.oyindonesia.support.env.ScenarioEnvironment;

import java.net.http.HttpClient;

/**
 * Everything a handler needs to do its job, passed to it rather than reached for
 * through statics.
 *
 * <p>One of these exists per scenario run. Handlers read configuration and open
 * connections through it, and record or resolve cross-step values through
 * {@link #responses()}.</p>
 */
public final class ExecutionContext {

    private final ScenarioEnvironment environment;
    private final ConnectionRegistry connections;
    private final ResponseContext responses;
    private final Gson gson;
    private final HttpClient httpClient;

    public ExecutionContext(ScenarioEnvironment environment,
                            ConnectionRegistry connections,
                            ResponseContext responses,
                            Gson gson,
                            HttpClient httpClient) {
        this.environment = environment;
        this.connections = connections;
        this.responses = responses;
        this.gson = gson;
        this.httpClient = httpClient;
    }

    public ScenarioEnvironment environment() {
        return environment;
    }

    public ConnectionRegistry connections() {
        return connections;
    }

    /** Captured responses from earlier steps, and the {@code $...} placeholder resolver. */
    public ResponseContext responses() {
        return responses;
    }

    public Gson gson() {
        return gson;
    }

    public HttpClient httpClient() {
        return httpClient;
    }
}
