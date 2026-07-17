package com.oyindonesia.support.scenario;

import java.util.Map;

public class DatabaseSeedDefinition {
    private String table;
    private Map<String, Object> data;

    public String getTable() {
        return table;
    }

    public Map<String, Object> getData() {
        return data;
    }
}
