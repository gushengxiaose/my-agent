package com.cyong.myagent.application;

import com.cyong.myagent.domain.QuestionReference;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class AgentServiceTest {

    private final AskQuestionService askQuestionService = mock(AskQuestionService.class);
    private final TimeService timeService = mock(TimeService.class);
    private final WeatherService weatherService = mock(WeatherService.class);
    private final AgentToolRegistry toolRegistry = new AgentToolRegistry(List.of(
            new InterviewQuestionToolForTest(askQuestionService),
            new TimeQueryToolForTest(timeService),
            new WeatherQueryToolForTest(weatherService)
    ));
    private final AgentService agentService = new AgentService(
            new AgentRouter(new AgentIntentClassifier(), toolRegistry)
    );

    @Test
    void shouldRouteJavaInterviewQuestion() {
        given(askQuestionService.ask("HashMap 的底层实现是什么？"))
                .willReturn(new ChatAnswer("HashMap 底层是数组+链表+红黑树",
                        List.of(new QuestionReference(1l, "HashMap 的底层实现是什么？"))));

        AgentReply reply = agentService.chat("HashMap 的底层实现是什么？");
        assertEquals(AgentIntent.JAVA_INTERVIEW, reply.intent());
        assertEquals("HashMap 底层是数组+链表+红黑树", reply.answer());
        assertEquals(1, reply.references().size());

    }
    @Test
    void shouldReturnUnknownWhenIntentCannotBeRecognized() {
        AgentReply reply = agentService.chat("帮我写一首诗");

        assertEquals(AgentIntent.UNKNOWN, reply.intent());
        assertTrue(reply.answer().contains("主要支持"));
        assertTrue(reply.references().isEmpty());

        verifyNoInteractions(askQuestionService, timeService, weatherService);
    }

    private record InterviewQuestionToolForTest(AskQuestionService service) implements AgentTool {
        @Override
        public String name() { return "interview_question"; }

        @Override
        public String description() { return "test"; }

        @Override
        public AgentToolResult execute(AgentToolRequest request) {
            return AgentToolResult.success(name(), "ok", service.ask(request.query()));
        }
    }

    private record TimeQueryToolForTest(TimeService service) implements AgentTool {
        @Override
        public String name() { return "time_query"; }

        @Override
        public String description() { return "test"; }

        @Override
        public AgentToolResult execute(AgentToolRequest request) {
            return AgentToolResult.success(name(), "ok", service.currentTime());
        }
    }

    private record WeatherQueryToolForTest(WeatherService service) implements AgentTool {
        @Override
        public String name() { return "weather_query"; }

        @Override
        public String description() { return "test"; }

        @Override
        public AgentToolResult execute(AgentToolRequest request) {
            return AgentToolResult.success(name(), "ok", service.queryWeather(request.query()));
        }
    }
}
