package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.GeneratedKnowledgeEntity;
import com.cyong.myagent.infrastructure.persistence.GeneratedKnowledgeJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;

class GeneratedKnowledgeServiceTest {

    private GeneratedKnowledgeJpaRepository repository;
    private GeneratedKnowledgeClassifier classifier;
    private RagKnowledgeService ragKnowledgeService;
    private GeneratedKnowledgeService service;

    @BeforeEach
    void setUp() {
        repository = mock(GeneratedKnowledgeJpaRepository.class);
        classifier = mock(GeneratedKnowledgeClassifier.class);
        ragKnowledgeService = mock(RagKnowledgeService.class);
        service = new GeneratedKnowledgeService(repository, classifier);
        given(repository.save(any(GeneratedKnowledgeEntity.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void shouldSaveGeneratedKnowledgeAsPendingWithoutIndexing() {
        given(classifier.classify("新的 Java 问题")).willReturn("Java 基础");

        InterviewQuestion saved = service.save("新的 Java 问题", "新的回答");

        assertEquals("新的 Java 问题", saved.title());
        verify(repository).save(any(GeneratedKnowledgeEntity.class));
        verify(ragKnowledgeService, never()).indexQuestion(any());
    }

    @Test
    void shouldPublishToVectorStoreOnlyAfterApproval() {
        GeneratedKnowledgeEntity entity = pendingEntity("ai-generated-test");
        given(repository.findById("ai-generated-test")).willReturn(Optional.of(entity));

        GeneratedKnowledgeReview result = service.approve("ai-generated-test", "reviewer-a");

        assertEquals(KnowledgeReviewStatus.APPROVED, result.status());
        assertEquals("reviewer-a", result.reviewedBy());
        assertEquals("RETRY_PENDING", result.publicationState());
        verify(ragKnowledgeService, never()).indexQuestion(any());
    }

    @Test
    void shouldRejectPendingKnowledgeWithoutIndexing() {
        GeneratedKnowledgeEntity entity = pendingEntity("ai-generated-test");
        given(repository.findById("ai-generated-test")).willReturn(Optional.of(entity));

        GeneratedKnowledgeReview result = service.reject("ai-generated-test", "reviewer-b");

        assertEquals(KnowledgeReviewStatus.REJECTED, result.status());
        verify(ragKnowledgeService, never()).indexQuestion(any());
    }

    @Test
    void shouldNotReviewKnowledgeTwice() {
        GeneratedKnowledgeEntity entity = pendingEntity("ai-generated-test");
        entity.approve("reviewer-a", Instant.now());
        given(repository.findById("ai-generated-test")).willReturn(Optional.of(entity));

        assertThrows(KnowledgeAlreadyReviewedException.class,
                () -> service.reject("ai-generated-test", "reviewer-b"));
    }

    private GeneratedKnowledgeEntity pendingEntity(String id) {
        return new GeneratedKnowledgeEntity(new InterviewQuestion(
                id,
                1,
                "ai-generated",
                "新的 Java 问题",
                "Java 基础",
                "AI生成",
                List.of("AI生成"),
                List.of("Java"),
                "简短回答",
                "详细回答",
                true
        ), Instant.now());
    }
}
