package com.cyong.myagent.infrastructure.agent;

import com.cyong.myagent.application.AgentRunContext;
import com.cyong.myagent.application.AgentRunContextHolder;
import com.cyong.myagent.application.AgentRunService;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.Arrays;

public class HarnessToolCallbackProvider implements ToolCallbackProvider {

    private final ToolCallbackProvider delegate;
    private final AgentRunService agentRunService;
    private final AgentRunContextHolder contextHolder;

    public HarnessToolCallbackProvider(ToolCallbackProvider delegate,
                                       AgentRunService agentRunService,
                                       AgentRunContextHolder contextHolder) {
        this.delegate = delegate;
        this.agentRunService = agentRunService;
        this.contextHolder = contextHolder;
    }

    @Override
    public ToolCallback[] getToolCallbacks() {
        return Arrays.stream(delegate.getToolCallbacks())
                .map(callback -> new HarnessToolCallback(callback, agentRunService, contextHolder))
                .toArray(ToolCallback[]::new);
    }

    private static final class HarnessToolCallback implements ToolCallback {

        private final ToolCallback delegate;
        private final AgentRunService agentRunService;
        private final AgentRunContextHolder contextHolder;

        private HarnessToolCallback(ToolCallback delegate,
                                    AgentRunService agentRunService,
                                    AgentRunContextHolder contextHolder) {
            this.delegate = delegate;
            this.agentRunService = agentRunService;
            this.contextHolder = contextHolder;
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return delegate.getToolDefinition();
        }

        @Override
        public String call(String input) {
            return invoke(input, null);
        }

        @Override
        public String call(String input, ToolContext toolContext) {
            return invoke(input, toolContext);
        }

        private String invoke(String input, ToolContext toolContext) {
            AgentRunContext context = contextHolder.current();
            if (context == null) {
                return toolContext == null ? delegate.call(input) : delegate.call(input, toolContext);
            }

            return agentRunService.executeStep(
                    context,
                    "tool",
                    getToolDefinition().name(),
                    () -> toolContext == null ? delegate.call(input) : delegate.call(input, toolContext)
            );
        }
    }
}
