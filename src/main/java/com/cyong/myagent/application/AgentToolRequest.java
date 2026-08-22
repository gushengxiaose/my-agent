package com.cyong.myagent.application;

import java.util.Map;

public record AgentToolRequest(String query, Map<String, Object> parameters) {
    public AgentToolRequest {
        parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
    }

    public AgentToolRequest(String query) {
        this(query, Map.of());
    }
}
