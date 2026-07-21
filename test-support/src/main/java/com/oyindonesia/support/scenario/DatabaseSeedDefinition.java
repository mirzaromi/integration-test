package com.oyindonesia.support.scenario;

/**
 * Defines a raw SQL statement to execute against the database before a step runs.
 * Example usage in JSON:
 * <pre>
 *   "seed": {
 *     "database": {
 *       "sql": "INSERT INTO orders (id, customer_name, item, quantity) VALUES (99, 'Alice', 'Coffee', 2)"
 *     }
 *   }
 * </pre>
 */
public class DatabaseSeedDefinition {
    private String sql;

    public String getSql() {
        return sql;
    }
}

