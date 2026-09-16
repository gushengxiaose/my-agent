package com.cyong.myagent.application;

import com.cyong.myagent.domain.ConversationMode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentRouterTest {

    @Test
    void shouldSelectInterviewToolForJavaQuestion() {
        AgentRouter router = new AgentRouter(new AgentIntentClassifier(), new AgentToolRegistry(List.of()));

        AgentRoute route = router.route("HashMap 的底层实现是什么？");

        assertEquals(AgentIntent.JAVA_INTERVIEW, route.intent());
        assertEquals("interview_question", route.toolName());
        assertTrue(route.handled());
    }

    @Test
    void shouldUseInterviewModeAsTheDefaultBoundary() {
        AgentRouter router = new AgentRouter(new AgentIntentClassifier(), new AgentToolRegistry(List.of()));

        AgentRoute route = router.route("给出一道基础题", ConversationMode.INTERVIEW);

        assertEquals(AgentIntent.JAVA_INTERVIEW, route.intent());
        assertEquals("interview_question", route.toolName());
    }

    @Test
    void shouldLeaveGeneralConversationForTheModel() {
        AgentRouter router = new AgentRouter(new AgentIntentClassifier(), new AgentToolRegistry(List.of()));

        AgentRoute route = router.route("你是谁？", ConversationMode.GENERAL);

        assertEquals(AgentIntent.UNKNOWN, route.intent());
        assertFalse(route.handled());
    }

    @Test
    void shouldNotTreatNaturalLanguageAdviceAsTimeQuery() {
        AgentRouter router = new AgentRouter(new AgentIntentClassifier(), new AgentToolRegistry(List.of()));

        AgentRoute route = router.route("我觉得你给出的建议不够专业，现在你从一个专业的技术人员以及辅导面试的角度给出更好的意见",
                ConversationMode.GENERAL);

        assertEquals(AgentIntent.UNKNOWN, route.intent());
        assertFalse(route.handled());
    }

    @Test
    void shouldKeepExplicitTimeQueriesOnTimeTool() {
        AgentRouter router = new AgentRouter(new AgentIntentClassifier(), new AgentToolRegistry(List.of()));

        AgentRoute route = router.route("现在几点？", ConversationMode.GENERAL);

        assertEquals(AgentIntent.TIME, route.intent());
        assertEquals("time_query", route.toolName());
    }
}
