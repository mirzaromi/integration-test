package com.oyindonesia.support.scenario;

import java.util.Map;

public class HttpAssertionDefinition {

    private int status;
    private Map<String, Object> body;

    public int getStatus() { return status; }
    public Map<String, Object> getBody() { return body; }
}
