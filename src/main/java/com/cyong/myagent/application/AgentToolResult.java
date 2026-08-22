package com.cyong.myagent.application;

import java.util.Map;

public record AgentToolResult(
        String toolName,
        boolean success,
        String message,
        Object data,
        String errorCode,
        Map<String, Object> metadata
) {
    public AgentToolResult {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public static AgentToolResult success(String toolName, String message, Object data) {
        return new AgentToolResult(toolName, true, message, data, null, Map.of());
    }

    public static AgentToolResult failure(String toolName, String errorCode, String message) {
        return new AgentToolResult(toolName, false, message, null, errorCode, Map.of());
    }
}
