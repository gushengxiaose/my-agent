package com.cyong.myagent.application;

public class AgentRunNotFoundException extends RuntimeException {
    public AgentRunNotFoundException(String runId) {
        super("Agent run 不存在: " + runId);
    }
}
