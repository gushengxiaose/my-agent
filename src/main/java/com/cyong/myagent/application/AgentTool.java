package com.cyong.myagent.application;

public interface AgentTool {

    String name();

    String description();

    AgentToolResult execute(AgentToolRequest request);
}
