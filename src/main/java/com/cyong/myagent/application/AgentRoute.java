package com.cyong.myagent.application;

public record AgentRoute(
        AgentIntent intent,
        String toolName
) {
    public boolean handled() {
        return toolName != null;
    }
}
