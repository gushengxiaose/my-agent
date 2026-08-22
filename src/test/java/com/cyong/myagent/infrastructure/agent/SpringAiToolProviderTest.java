package com.cyong.myagent.infrastructure.agent;

import com.cyong.myagent.application.AskQuestionService;
import com.cyong.myagent.application.TimeService;
import com.cyong.myagent.application.WeatherService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class SpringAiToolProviderTest {

    @Test
    void shouldExposeAnnotatedToolsToSpringAi() {
        ToolCallbackProvider provider = MethodToolCallbackProvider.builder()
                .toolObjects(
                        new InterviewQuestionTool(mock(AskQuestionService.class)),
                        new TimeQueryTool(mock(TimeService.class)),
                        new WeatherQueryTool(mock(WeatherService.class)))
                .build();

        List<String> names = List.of(provider.getToolCallbacks()).stream()
                .map(callback -> callback.getToolDefinition().name())
                .sorted()
                .toList();

        assertEquals(List.of("interview_question", "time_query", "weather_query"), names);
        assertTrue(List.of(provider.getToolCallbacks()).stream()
                .allMatch(callback -> !callback.getToolDefinition().inputSchema().isBlank()));
    }
}
