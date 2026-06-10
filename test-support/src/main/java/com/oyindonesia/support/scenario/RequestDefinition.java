package com.oyindonesia.support.scenario;

import java.util.Map;

public class RequestDefinition {

    private String method;
    private String path;
    private Map<String, String> headers;
    private Map<String, Object> body;

    public String getMethod() { return method; }
    public String getPath() { return path; }
    public Map<String, String> getHeaders() { return headers; }
    public Map<String, Object> getBody() { return body; }
}
