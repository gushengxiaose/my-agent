package com.cyong.myagent.application;

import com.cyong.myagent.domain.ConversationMode;
import org.springframework.stereotype.Service;

@Service
public class AgentRouter {

    private final AgentIntentClassifier intentClassifier;
    private final AgentToolRegistry toolRegistry;

    public AgentRouter(AgentIntentClassifier intentClassifier,
                       AgentToolRegistry toolRegistry) {
        this.intentClassifier = intentClassifier;
        this.toolRegistry = toolRegistry;
    }

    public AgentRoute route(String message) {
        return route(message, null);
    }

    public AgentRoute route(String message, ConversationMode mode) {
        AgentIntent intent = intentClassifier.classify(message);
        if (intent == AgentIntent.UNKNOWN && mode == ConversationMode.INTERVIEW) {
            intent = AgentIntent.JAVA_INTERVIEW;
        }

        String toolName = switch (intent) {
            case JAVA_INTERVIEW -> "interview_question";
            case TIME -> "time_query";
            case WEATHER -> "weather_query";
            case UNKNOWN -> null;
        };
        return new AgentRoute(intent, toolName);
    }

    public AgentToolResult execute(AgentRoute route, AgentToolRequest request) {
        if (route == null || !route.handled()) {
            return AgentToolResult.failure(null, "NO_TOOL_SELECTED", "当前请求不需要调用工具");
        }
        return toolRegistry.execute(route.toolName(), request);
    }
}
