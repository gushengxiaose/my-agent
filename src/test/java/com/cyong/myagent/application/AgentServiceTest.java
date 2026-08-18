package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class AgentServiceTest {

    private final AgentIntentClassifier intentClassifier = new AgentIntentClassifier();
    private final AskQuestionService askQuestionService = mock(AskQuestionService.class);
    private final TimeService timeService = mock(TimeService.class);
    private final WeatherService weatherService = mock(WeatherService.class);

    public final AgentService agentService = new AgentService(intentClassifier, askQuestionService, timeService, weatherService);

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
}