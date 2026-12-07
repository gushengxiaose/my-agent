package com.cyong.myagent.application;

import com.cyong.myagent.domain.QuestionReference;

import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMessage;
import com.cyong.myagent.domain.ConversationMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ConversationServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-18T04:00:00Z");
    private static final String CONVERSATION_ID = "conversation-1";

    private ConversationRepository conversationRepository;
    private RecentConversationMemory recentConversationMemory;
    private AskQuestionService askQuestionService;
    private QwenChatService qwenChatService;
    private ConversationService conversationService;

    @BeforeEach
    void setUp() {
        conversationRepository = mock(ConversationRepository.class);
        recentConversationMemory = mock(RecentConversationMemory.class);
        askQuestionService = mock(AskQuestionService.class);
        qwenChatService = mock(QwenChatService.class);
        conversationService = new ConversationService(
                conversationRepository,
                recentConversationMemory,
                askQuestionService,
                qwenChatService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldUseRagAnswerAndPersistExchangeForInterviewConversation() {
        Conversation conversation = conversation(ConversationMode.INTERVIEW);
        QuestionReference reference = new QuestionReference(1L, "HashMap 的底层实现原理");
        given(conversationRepository.findById(CONVERSATION_ID)).willReturn(Optional.of(conversation));
        given(recentConversationMemory.get(CONVERSATION_ID, NOW)).willReturn(List.of());
        given(conversationRepository.findRecentMessages(CONVERSATION_ID, 20)).willReturn(List.of());
        given(askQuestionService.ask("HashMap 是什么？"))
                .willReturn(new ChatAnswer("RAG 回答", List.of(reference)));

        ConversationReply reply = conversationService.chat(CONVERSATION_ID, " HashMap 是什么？ ");

        assertEquals("RAG 回答", reply.answer());
        assertEquals(List.of(reference), reply.references());
        verify(qwenChatService, never()).chat(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyList());
        assertPersistedExchange("HashMap 是什么？", "RAG 回答", List.of(reference));
    }

    @Test
    void shouldReportUserVisibleProgressForKnowledgeBaseAnswer() {
        Conversation conversation = conversation(ConversationMode.INTERVIEW);
        given(conversationRepository.findById(CONVERSATION_ID)).willReturn(Optional.of(conversation));
        given(recentConversationMemory.get(CONVERSATION_ID, NOW)).willReturn(List.of());
        given(conversationRepository.findRecentMessages(CONVERSATION_ID, 20)).willReturn(List.of());
        given(askQuestionService.ask("HashMap 是什么？"))
                .willReturn(new ChatAnswer("RAG 回答", List.of(new QuestionReference("hashmap-1", "HashMap"))));
        List<ConversationProgress> progress = new ArrayList<>();

        conversationService.chat(CONVERSATION_ID, "HashMap 是什么？", progress::add);

        assertEquals(List.of(
                "understanding", "routing", "retrieval", "persistence"
        ), progress.stream().map(ConversationProgress::stage).toList());
    }

    @Test
    void shouldFallBackToQwenWhenInterviewKnowledgeBaseHasNoReference() {
        Conversation conversation = conversation(ConversationMode.INTERVIEW);
        List<ConversationMessage> history = List.of(message(1L, "user", "上一问", NOW.minusSeconds(60)));
        given(conversationRepository.findById(CONVERSATION_ID)).willReturn(Optional.of(conversation));
        given(recentConversationMemory.get(CONVERSATION_ID, NOW)).willReturn(history);
        given(askQuestionService.ask("解释一下操作系统死锁"))
                .willReturn(new ChatAnswer("题库未命中", List.of()));
        given(qwenChatService.chat("解释一下操作系统死锁", history)).willReturn("千问回答");

        ConversationReply reply = conversationService.chat(CONVERSATION_ID, "解释一下操作系统死锁");

        assertEquals("千问回答", reply.answer());
        assertTrue(reply.references().isEmpty());
        verify(qwenChatService).chat("解释一下操作系统死锁", history);
        assertPersistedExchange("解释一下操作系统死锁", "千问回答", List.of());
    }

    @Test
    void shouldGenerateAiAnswerInsteadOfReusingPreviousRedisQuestion() {
        Conversation conversation = conversation(ConversationMode.INTERVIEW);
        List<ConversationMessage> history = List.of(
                message(1L, "user", "缓存击穿，缓存穿透，缓存雪崩是什么", NOW.minusSeconds(60)),
                message(2L, "assistant", "这是旧题库答案", NOW.minusSeconds(59))
        );
        String message = "redis保存缓存时中文乱码是什么原因";
        given(conversationRepository.findById(CONVERSATION_ID)).willReturn(Optional.of(conversation));
        given(recentConversationMemory.get(CONVERSATION_ID, NOW)).willReturn(history);
        given(qwenChatService.chat(message, history)).willReturn("AI 生成的 Redis 中文编码排查建议");
        given(askQuestionService.ask(message)).willReturn(new ChatAnswer("题库未命中", List.of()));
        List<ConversationProgress> progress = new ArrayList<>();

        ConversationReply reply = conversationService.chat(CONVERSATION_ID, message, progress::add);

        assertEquals("AI 生成的 Redis 中文编码排查建议", reply.answer());
        assertTrue(reply.aiGenerated());
        assertTrue(reply.references().isEmpty());
        assertTrue(progress.stream()
                .anyMatch(item -> item.message().equals("本地题库未命中，正在调用 AI 生成回答")));
        verify(qwenChatService).chat(message, history);
        assertPersistedExchange(message, "AI 生成的 Redis 中文编码排查建议", List.of());
    }

    @Test
    void shouldLoadRecentHistoryFromMySqlAndWarmRedisForGeneralConversation() {
        Conversation conversation = conversation(ConversationMode.GENERAL);
        List<ConversationMessage> history = List.of(
                message(1L, "user", "我叫小勇", NOW.minusSeconds(120)),
                message(2L, "assistant", "你好，小勇", NOW.minusSeconds(119))
        );
        given(conversationRepository.findById(CONVERSATION_ID)).willReturn(Optional.of(conversation));
        given(recentConversationMemory.get(CONVERSATION_ID, NOW)).willReturn(List.of());
        given(conversationRepository.findRecentMessages(CONVERSATION_ID, 20)).willReturn(history);
        given(qwenChatService.chat("我叫什么？", history)).willReturn("你叫小勇");

        ConversationReply reply = conversationService.chat(CONVERSATION_ID, "我叫什么？");

        assertEquals("你叫小勇", reply.answer());
        verify(recentConversationMemory).replace(CONVERSATION_ID, history);
        verify(qwenChatService).chat("我叫什么？", history);
        assertPersistedExchange("我叫什么？", "你叫小勇", List.of());
    }

    private void assertPersistedExchange(String expectedUserContent,
                                         String expectedAssistantContent,
                                         List<QuestionReference> expectedReferences) {
        ArgumentCaptor<ConversationMessage> userCaptor = ArgumentCaptor.forClass(ConversationMessage.class);
        ArgumentCaptor<ConversationMessage> assistantCaptor = ArgumentCaptor.forClass(ConversationMessage.class);
        verify(conversationRepository).appendExchange(
                org.mockito.ArgumentMatchers.eq(CONVERSATION_ID),
                userCaptor.capture(),
                assistantCaptor.capture()
        );

        ConversationMessage userMessage = userCaptor.getValue();
        ConversationMessage assistantMessage = assistantCaptor.getValue();
        assertEquals(expectedUserContent, userMessage.content());
        assertEquals("user", userMessage.role());
        assertEquals(expectedAssistantContent, assistantMessage.content());
        assertEquals("assistant", assistantMessage.role());
        assertEquals(expectedReferences, assistantMessage.references());
        verify(recentConversationMemory).append(CONVERSATION_ID, List.of(userMessage, assistantMessage), NOW);
    }

    private Conversation conversation(ConversationMode mode) {
        return new Conversation(CONVERSATION_ID, "测试会话", mode, NOW, NOW);
    }

    private ConversationMessage message(Long id, String role, String content, Instant createdAt) {
        return new ConversationMessage(id, CONVERSATION_ID, role, content, List.of(), createdAt);
    }
}
