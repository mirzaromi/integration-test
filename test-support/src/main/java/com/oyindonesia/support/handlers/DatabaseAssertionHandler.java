package com.oyindonesia.support.handlers;

import com.google.gson.JsonObject;
import com.oyindonesia.support.AssertionUtils;
import com.oyindonesia.support.engine.AssertionHandler;
import com.oyindonesia.support.engine.ExecutionContext;
import com.oyindonesia.support.scenario.DatabaseAssertionDefinition;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that a row does — or deliberately does not — exist, and that its columns
 * hold the expected values.
 */
public class DatabaseAssertionHandler implements AssertionHandler {

    @Override
    public String key() {
        return "database";
    }

    @Override
    public void verify(JsonObject config, ExecutionContext context) throws Exception {
        DatabaseAssertionDefinition definition =
                context.gson().fromJson(config, DatabaseAssertionDefinition.class);
        if (definition.getTable() == null || definition.getTable().isBlank()) {
            throw new IllegalArgumentException("Database assertion requires a 'table'");
        }

        Map<String, Object> where = definition.getWhere() != null
                ? definition.getWhere()
                : Collections.emptyMap();

        List<Object> parameters = new ArrayList<>(where.size());
        StringBuilder sql = new StringBuilder("SELECT * FROM ").append(definition.getTable());
        if (!where.isEmpty()) {
            sql.append(" WHERE ");
            boolean first = true;
            for (Map.Entry<String, Object> entry : where.entrySet()) {
                if (!first) {
                    sql.append(" AND ");
                }
                sql.append(entry.getKey()).append(" = ?");
                parameters.add(context.responses().resolve(entry.getValue()));
                first = false;
            }
        }

        try (Connection connection = context.connections().jdbc();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {

            for (int i = 0; i < parameters.size(); i++) {
                AssertionUtils.setSmartParameter(statement, i + 1, parameters.get(i));
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                boolean found = resultSet.next();

                if (!definition.expectsRow()) {
                    assertFalse(found, "[Database] Expected no row in '" + definition.getTable()
                            + "' matching " + where + " but found one");
                    return;
                }

                assertTrue(found, "[Database] No row found in table '" + definition.getTable()
                        + "' matching WHERE: " + where);

                if (definition.getMatch() == null) {
                    return;
                }
                for (Map.Entry<String, Object> entry : definition.getMatch().entrySet()) {
                    Object expected = context.responses().resolve(entry.getValue());
                    Object actual = resultSet.getObject(entry.getKey());
                    AssertionUtils.assertValuesEqual(entry.getKey(), expected, actual);
                }
            }
        }
    }
}
