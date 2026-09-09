package com.cyong.myagent.attachment.application;

import com.cyong.myagent.application.AgentRunContext;
import com.cyong.myagent.application.AgentRunService;
import com.cyong.myagent.application.ConversationRepository;
import com.cyong.myagent.application.GeneratedKnowledgeReview;
import com.cyong.myagent.application.GeneratedKnowledgeService;
import com.cyong.myagent.application.KnowledgeReviewStatus;
import com.cyong.myagent.application.RecentConversationMemory;
import com.cyong.myagent.attachment.domain.AttachmentType;
import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AttachmentAnalysisServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-28T04:00:00Z");

    private AttachmentTextExtractionService extractionService;
    private AttachmentAiClient aiClient;
    private AttachmentRecommendationService recommendationService;
    private GeneratedKnowledgeService generatedKnowledgeService;
    private AgentRunService agentRunService;
    private ConversationRepository conversationRepository;
    private RecentConversationMemory recentConversationMemory;
    private AttachmentAnalysisService service;

    @BeforeEach
    void setUp() {
        extractionService = mock(AttachmentTextExtractionService.class);
        aiClient = mock(AttachmentAiClient.class);
        recommendationService = mock(AttachmentRecommendationService.class);
        generatedKnowledgeService = mock(GeneratedKnowledgeService.class);
        agentRunService = mock(AgentRunService.class);
        conversationRepository = mock(ConversationRepository.class);
        recentConversationMemory = mock(RecentConversationMemory.class);
        AttachmentProperties properties = new AttachmentProperties();
        service = new AttachmentAnalysisService(
                extractionService,
                aiClient,
                recommendationService,
                generatedKnowledgeService,
                agentRunService,
                conversationRepository,
                recentConversationMemory,
                properties,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
        given(agentRunService.start(any(), any(), any()))
                .willReturn(new AgentRunContext("run-1", "conversation-1", "attachment_analysis", NOW));
        given(agentRunService.executeStep(any(), any(), any(), any()))
                .willAnswer(invocation -> ((java.util.function.Supplier<?>) invocation.getArgument(3)).get());
    }

    @Test
    void shouldImportInterviewDocumentAsPendingReviewAndPersistConversation() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "redis-notes.txt", "text/plain", "content".getBytes());
        given(conversationRepository.findById("conversation-1")).willReturn(Optional.of(new Conversation(
                "conversation-1", "Redis", ConversationMode.INTERVIEW, NOW, NOW)));
        given(extractionService.validate(file)).willReturn("redis-notes.txt");
        given(extractionService.extract(file)).willReturn(new AttachmentExtractedContent(
                "redis-notes.txt", "text/plain", "问题：Redis 缓存击穿是什么？\n答案：热点 key 失效。", false));
        given(aiClient.analyze(any(), any(), any())).willReturn(new AttachmentContentAnalysis(
                AttachmentType.INTERVIEW_KNOWLEDGE,
                "Redis 面试资料",
                List.of("Redis"),
                List.of(new AttachmentKnowledgeCandidate(
                        "Redis 缓存击穿是什么？",
                        "Redis",
                        "中等",
                        List.of("Redis"),
                        List.of("缓存击穿"),
                        "热点 key 失效。",
                        "热点 key 失效后，大量请求同时访问数据库。"
                ))
        ));
        given(recommendationService.recommend(any(), any())).willReturn(List.of());
        given(generatedKnowledgeService.saveImported(any())).willReturn(new GeneratedKnowledgeReview(
                "user-upload-1", "Redis 缓存击穿是什么？", "Redis", "简答", "详答",
                List.of("Redis"), List.of("缓存击穿"), KnowledgeReviewStatus.PENDING_REVIEW,
                NOW, null, null
        ));

        List<AttachmentProgress> progress = new ArrayList<>();
        AttachmentAnalysisResult result = service.analyze(
                file,
                "这是一份 Redis 面试题，希望充实知识库",
                "conversation-1",
                progress::add
        );

        assertEquals(AttachmentType.INTERVIEW_KNOWLEDGE, result.detectedType());
        assertEquals(1, result.pendingKnowledgeCount());
        assertEquals(List.of("user-upload-1"), result.pendingKnowledgeIds());
        verify(generatedKnowledgeService).saveImported(any());
        verify(conversationRepository).appendExchange(any(), any(), any());
        verify(agentRunService).succeed(any());
        assertEquals(List.of(
                "validation", "extraction", "classification", "retrieval", "knowledge", "persistence"
        ), progress.stream().map(AttachmentProgress::stage).toList());
    }
}
