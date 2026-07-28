package com.oyindonesia.support.scenario;

import java.util.Map;

/**
 * Asserts about a database row.
 *
 * <p>Set {@code "exists": false} to assert the opposite — that no row matches
 * {@code where} — which is how a scenario proves a rejected request wrote nothing.</p>
 *
 * <p>The retry budget is read generically from {@code awaitSeconds} on the assertion
 * object by the executor, so it is not repeated here.</p>
 */
public class DatabaseAssertionDefinition {

    private String table;
    private Map<String, Object> where;  // columns to filter by (supports $response.* placeholders)
    private Map<String, Object> match;  // columns to assert (supports $response.* placeholders)
    private Boolean exists;             // absent means "a matching row must exist"

    public String getTable() { return table; }

    public Map<String, Object> getWhere() { return where; }

    public Map<String, Object> getMatch() { return match; }

    public boolean expectsRow() { return exists == null || exists; }
}
