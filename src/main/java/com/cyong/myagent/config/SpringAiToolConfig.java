package com.cyong.myagent.config;

import com.cyong.myagent.infrastructure.agent.InterviewQuestionTool;
import com.cyong.myagent.infrastructure.agent.HarnessToolCallbackProvider;
import com.cyong.myagent.infrastructure.agent.TimeQueryTool;
import com.cyong.myagent.infrastructure.agent.WeatherQueryTool;
import com.cyong.myagent.application.AgentRunContextHolder;
import com.cyong.myagent.application.AgentRunService;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnExpression("'${spring.ai.model.chat:none}' == 'dashscope' or '${spring.ai.model.chat:none}' == 'ollama'")
public class SpringAiToolConfig {

    @Bean
    ToolCallbackProvider agentToolCallbackProvider(
            InterviewQuestionTool interviewQuestionTool,
            TimeQueryTool timeQueryTool,
            WeatherQueryTool weatherQueryTool,
            AgentRunService agentRunService,
            AgentRunContextHolder contextHolder) {
        ToolCallbackProvider provider = MethodToolCallbackProvider.builder()
                .toolObjects(interviewQuestionTool, timeQueryTool, weatherQueryTool)
                .build();
        return new HarnessToolCallbackProvider(provider, agentRunService, contextHolder);
    }
}
