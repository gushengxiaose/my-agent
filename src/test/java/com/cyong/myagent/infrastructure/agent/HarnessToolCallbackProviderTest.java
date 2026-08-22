package com.cyong.myagent.infrastructure.agent;

import com.cyong.myagent.application.AgentRunContext;
import com.cyong.myagent.application.AgentRunContextHolder;
import com.cyong.myagent.application.AgentRunService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class HarnessToolCallbackProviderTest {

    @Test
    void shouldRecordModelToolCallWhenRunContextExists() {
        ToolCallback delegate = mock(ToolCallback.class);
        given(delegate.getToolDefinition()).willReturn(ToolDefinition.builder()
                .name("time_query")
                .description("查询时间")
                .inputSchema("{\"type\":\"object\"}")
                .build());
        given(delegate.call("{}")) .willReturn("12:00");

        ToolCallbackProvider delegateProvider = () -> new ToolCallback[]{delegate};
        AgentRunService runService = mock(AgentRunService.class);
        AgentRunContextHolder holder = new AgentRunContextHolder();
        AgentRunContext context = new AgentRunContext("run-1", "conversation-1", "general", Instant.now());
        given(runService.executeStep(eq(context), eq("tool"), eq("time_query"), any()))
                .willAnswer(invocation -> ((java.util.function.Supplier<String>) invocation.getArgument(3)).get());

        HarnessToolCallbackProvider provider = new HarnessToolCallbackProvider(delegateProvider, runService, holder);
        String result = holder.execute(context, () -> provider.getToolCallbacks()[0].call("{}"));

        assertEquals("12:00", result);
    }
}
