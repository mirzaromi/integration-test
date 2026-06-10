package com.oyindonesia.support.scenario;

import java.util.Map;

public class DatabaseAssertionDefinition {

    private String table;
    private Map<String, Object> where;  // columns to filter by (supports $response.* placeholders)
    private Map<String, Object> match;  // columns to assert (supports $response.* placeholders)
    private int awaitSeconds;           // 0 means no async waiting (sync assertion)

    public String getTable() { return table; }
    public Map<String, Object> getWhere() { return where; }
    public Map<String, Object> getMatch() { return match; }
    public int getAwaitSeconds() { return awaitSeconds; }
}
