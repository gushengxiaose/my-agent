package com.cyong.myagent.application;

import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class AgentToolRegistry {

    private final Map<String, AgentTool> tools;

    public AgentToolRegistry(List<AgentTool> tools) {
        this.tools = tools.stream().collect(Collectors.toUnmodifiableMap(
                AgentTool::name,
                Function.identity(),
                (first, second) -> first
        ));
    }

    public AgentToolResult execute(String toolName, AgentToolRequest request) {
        AgentTool tool = tools.get(toolName);
        if (tool == null) {
            return AgentToolResult.failure(toolName, "TOOL_NOT_FOUND", "工具不存在: " + toolName);
        }

        try {
            return tool.execute(request == null ? new AgentToolRequest("") : request);
        } catch (RuntimeException exception) {
            return AgentToolResult.failure(toolName, "TOOL_EXECUTION_FAILED", exception.getMessage());
        }
    }

    public List<AgentToolDescriptor> list() {
        return tools.values().stream()
                .map(tool -> new AgentToolDescriptor(tool.name(), tool.description()))
                .sorted(Comparator.comparing(AgentToolDescriptor::name))
                .toList();
    }

    public record AgentToolDescriptor(String name, String description) {
    }
}
