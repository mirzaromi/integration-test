package com.oyindonesia.support.handlers;

import com.google.gson.JsonObject;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.engine.SeedHandler;
import com.oyindonesia.support.scenario.DatabaseSeedDefinition;

import java.sql.Connection;
import java.sql.Statement;

/** Runs a raw SQL statement before a step, to put the database in a known state. */
public class DatabaseSeedHandler implements SeedHandler {

    @Override
    public String key() {
        return "database";
    }

    @Override
    public void seed(JsonObject config, ExecutionContext context) throws Exception {
        DatabaseSeedDefinition definition = context.gson().fromJson(config, DatabaseSeedDefinition.class);
        if (definition.getSql() == null || definition.getSql().isBlank()) {
            throw new IllegalArgumentException("Database seed requires a 'sql' statement");
        }

        // Resolving placeholders lets a seed reference something an earlier step created.
        String sql = context.responses().resolveTemplate(definition.getSql());

        try (Connection connection = context.connections().jdbc();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
