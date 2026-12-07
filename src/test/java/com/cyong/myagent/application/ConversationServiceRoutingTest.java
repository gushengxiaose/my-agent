package com.cyong.myagent.application;

import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ConversationServiceRoutingTest {

    private static final String CONVERSATION_ID = "conversation-1";
    private static final Instant NOW = Instant.parse("2026-08-22T04:00:00Z");

    private ConversationRepository conversationRepository;
    private RecentConversationMemory recentConversationMemory;
    private QwenChatService qwenChatService;
    private TimeService timeService;
    private ConversationService conversationService;

    @BeforeEach
    void setUp() {
        conversationRepository = mock(ConversationRepository.class);
        recentConversationMemory = mock(RecentConversationMemory.class);
        AskQuestionService askQuestionService = mock(AskQuestionService.class);
        qwenChatService = mock(QwenChatService.class);
        GeneratedKnowledgeService generatedKnowledgeService = mock(GeneratedKnowledgeService.class);
        timeService = mock(TimeService.class);
        AgentToolRegistry registry = new AgentToolRegistry(List.of(new TimeTool(timeService)));

        conversationService = new ConversationService(
                conversationRepository,
                recentConversationMemory,
                askQuestionService,
                qwenChatService,
                generatedKnowledgeService,
                registry,
                null,
                new AgentRouter(new AgentIntentClassifier(), registry),
                null,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldUseTimeToolInsteadOfCallingModel() {
        Conversation conversation = new Conversation(
                CONVERSATION_ID, "时间查询", ConversationMode.GENERAL, NOW, NOW
        );
        given(conversationRepository.findById(CONVERSATION_ID)).willReturn(Optional.of(conversation));
        given(recentConversationMemory.get(CONVERSATION_ID, NOW)).willReturn(List.of());
        given(conversationRepository.findRecentMessages(CONVERSATION_ID, 20)).willReturn(List.of());
        given(timeService.currentTime()).willReturn("现在时间是：2026-08-22 12:00:00");

        ConversationReply reply = conversationService.chat(CONVERSATION_ID, "现在几点？");

        assertEquals("现在时间是：2026-08-22 12:00:00", reply.answer());
        assertFalse(reply.aiGenerated());
        verify(timeService).currentTime();
        verify(qwenChatService, never()).chat(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyList());
    }

    private record TimeTool(TimeService service) implements AgentTool {
        @Override
        public String name() {
            return "time_query";
        }

        @Override
        public String description() {
            return "test";
        }

        @Override
        public AgentToolResult execute(AgentToolRequest request) {
            return AgentToolResult.success(name(), "ok", service.currentTime());
        }
    }
}
