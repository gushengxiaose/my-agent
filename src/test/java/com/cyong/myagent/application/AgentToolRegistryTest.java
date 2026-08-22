package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentToolRegistryTest {

    @Test
    void shouldExecuteRegisteredTool() {
        AgentTool tool = new AgentTool() {
            @Override
            public String name() {
                return "echo";
            }

            @Override
            public String description() {
                return "回显输入";
            }

            @Override
            public AgentToolResult execute(AgentToolRequest request) {
                return AgentToolResult.success(name(), request.query(), request.query());
            }
        };

        AgentToolRegistry registry = new AgentToolRegistry(List.of(tool));

        AgentToolResult result = registry.execute("echo", new AgentToolRequest("hello"));

        assertTrue(result.success());
        assertEquals("hello", result.data());
    }

    @Test
    void shouldReturnStructuredFailureWhenToolDoesNotExist() {
        AgentToolRegistry registry = new AgentToolRegistry(List.of());

        AgentToolResult result = registry.execute("missing", new AgentToolRequest("hello"));

        assertFalse(result.success());
        assertEquals("TOOL_NOT_FOUND", result.errorCode());
    }
}
