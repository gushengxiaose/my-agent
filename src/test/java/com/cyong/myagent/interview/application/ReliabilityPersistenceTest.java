package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.*;
import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.*;
import com.cyong.myagent.interview.domain.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
class ReliabilityPersistenceTest {
    @Autowired InterviewSessionService sessions;
    @Autowired InterviewSessionJpaRepository sessionRows;
    @Autowired InterviewTurnJpaRepository turns;
    @Autowired InterviewQuestionReviewStateJpaRepository reviews;
    @Autowired InterviewKnowledgeMasteryJpaRepository mastery;
    @Autowired QuestionRepository questions;
    @Autowired PlatformTransactionManager manager;
    @Autowired GeneratedKnowledgeService generated;
    @Autowired GeneratedKnowledgeJpaRepository generatedRows;
    @Autowired KnowledgePublicationService publisher;
    @Autowired AgentRunService traces;
    @Autowired AgentRunRepository runs;
    @MockitoBean InterviewAnswerEvaluator evaluator;
    @MockitoSpyBean RagKnowledgeService rag;

    private String seed() {
        var question = questions.findById("java-collection-2").orElseThrow();
        var id = UUID.randomUUID().toString();
        new TransactionTemplate(manager).execute(status -> {
            var session = new InterviewSessionEntity(id, "Java", "Java 集合", "中等", 1, Instant.now());
            session.selectQuestion(question, 1, Instant.now());
            sessionRows.save(session);
            turns.save(new InterviewTurnEntity(id, 1, question, question.title(), false, Instant.now()));
            return null;
        });
        return id;
    }
    private InterviewEvaluation valid() {
        return new InterviewEvaluation(90,90,90,90,90, List.of("数组"), List.of(), List.of(),
                List.of(), false, "", List.of("java-collection-2"));
    }
    @Test void fallbackCanRetrySameTurnWithoutUpdatingLearningAndCompletedRetryIsNotDuplicated() {
        String id = seed();
        long beforeMastery = mastery.count(), beforeReviews = reviews.count();
        when(evaluator.evaluate(any(), anyString(), anyString()))
                .thenReturn(valid().withSource(EvaluationSource.FALLBACK, "MODEL_UNAVAILABLE"), valid());
        var first = sessions.submitAnswer(id, "数组和链表");
        assertFalse(first.canContinue());
        assertNull(first.review());
        assertEquals(beforeMastery, mastery.count());
        assertEquals(beforeReviews, reviews.count());
        assertEquals(InterviewTurnStatus.ASKED, turns.findBySessionIdOrderBySequenceNoAsc(id).get(0).getStatus());
        assertThrows(InterviewSessionStateException.class, () -> sessions.next(id));
        var second = sessions.submitAnswer(id, "补充数组和链表的实现");
        assertTrue(second.completed());
        assertNotNull(second.review());
        assertEquals(1, turns.findBySessionIdOrderBySequenceNoAsc(id).size());
        assertThrows(InterviewSessionStateException.class, () -> sessions.submitAnswer(id, "重复提交"));
        verify(evaluator, times(2)).evaluate(any(), anyString(), anyString());
    }
    @Test void claimCommitsBeforeModelCallAndCompetingRequestCannotScoreSameTurn() throws Exception {
        String id = seed();
        var entered = new CountDownLatch(1); var release = new CountDownLatch(1);
        when(evaluator.evaluate(any(), anyString(), anyString())).thenAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals(InterviewSessionStatus.EVALUATING, sessionRows.findById(id).orElseThrow().getStatus());
            entered.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
            return valid();
        });
        var pool = Executors.newSingleThreadExecutor();
        try {
            var first = pool.submit(() -> sessions.submitAnswer(id, "数组"));
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            assertThrows(InterviewSessionStateException.class, () -> sessions.submitAnswer(id, "另一个提交"));
            assertThrows(InterviewSessionStateException.class, () -> sessions.finish(id));
            release.countDown();
            assertTrue(first.get(5, TimeUnit.SECONDS).completed());
            verify(evaluator, times(1)).evaluate(any(), anyString(), anyString());
        } finally { release.countDown(); pool.shutdownNow(); }
    }
    @Test void expiredClaimCanBeRecoveredAndLateModelResultIsRejected() {
        String id = seed();
        when(evaluator.evaluate(any(), anyString(), anyString())).thenAnswer(call -> {
            new TransactionTemplate(manager).execute(status -> {
                var row = sessionRows.findById(id).orElseThrow();
                row.claimEvaluation("replacement-token", Instant.now().minusSeconds(300));
                sessionRows.save(row); return null;
            });
            sessions.recoverAbandonedEvaluations();
            return valid();
        });
        assertThrows(InterviewSessionStateException.class, () -> sessions.submitAnswer(id, "数组"));
        assertEquals(InterviewSessionStatus.WAITING_FOR_ANSWER, sessionRows.findById(id).orElseThrow().getStatus());
        assertEquals(InterviewTurnStatus.ASKED, turns.findBySessionIdOrderBySequenceNoAsc(id).get(0).getStatus());
    }
    @Test void approvalRollbackNeverPublishesAndCommittedRetryIsDurable() {
        var question = generated.save("测试知识 " + UUID.randomUUID(), "数组的原理");
        new TransactionTemplate(manager).execute(status -> {
            generated.approve(question.id(), "tester"); status.setRollbackOnly(); return null;
        });
        publisher.publish(question.id());
        verify(rag, never()).indexQuestion(any());
        assertEquals(KnowledgeReviewStatus.PENDING_REVIEW, generatedRows.findById(question.id()).orElseThrow().getStatus());
        generated.approve(question.id(), "tester");
        doThrow(new IllegalStateException("vector unavailable")).when(rag).indexQuestion(any());
        publisher.publish(question.id());
        assertEquals("RETRY_PENDING", generatedRows.findById(question.id()).orElseThrow().getPublicationState());
        doNothing().when(rag).indexQuestion(any());
        publisher.publish(question.id());
        assertEquals("INDEXED", generatedRows.findById(question.id()).orElseThrow().getPublicationState());
        assertThrows(KnowledgeAlreadyReviewedException.class, () -> generated.reject(question.id(), "tester"));
    }
    @Test void traceSurvivesBusinessRollbackAndAggregateQueriesIncludeTraining() {
        var before = traces.metrics();
        var context = traces.start(null, "interview_training", "test");
        new TransactionTemplate(manager).execute(status -> {
            traces.succeed(context);
            assertEquals("RUNNING", runs.findById(context.runId()).orElseThrow().toDetail(List.of()).status().name());
            status.setRollbackOnly(); return null;
        });
        assertEquals(AgentRunStatus.FAILED, traces.findById(context.runId()).status());
        var success = traces.start(null, "interview_training", "test");
        traces.recordQualitySignals(success, true, false);
        traces.succeed(success);
        var after = traces.metrics();
        assertEquals(before.failedRuns() + 1, after.failedRuns());
        assertEquals(before.groundedInterviewRuns() + 1, after.groundedInterviewRuns());
    }
    @Test void traceCommitFailureDoesNotPoisonBusinessTransaction() {
        String id = UUID.randomUUID().toString();
        new TransactionTemplate(manager).execute(status -> {
            traces.start(null, "x".repeat(300), "Invalid trace column length");
            sessionRows.save(new InterviewSessionEntity(id, "Java", "Java 基础", "中等", 1, Instant.now()));
            return null;
        });
        assertTrue(sessionRows.existsById(id));
    }
    @Test void historyUsesBoundedSummaryAndRetrievalDoesNotHoldBusinessTransaction() {
        doAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return List.of();
        }).when(rag).retrieveQuestion(anyString());
        sessions.create("Java", "Java 集合", "中等", 2);
        var page = sessions.findAll(0, 2);
        assertTrue(page.size() <= 2);
        assertNotNull(page.get(0).currentQuestion());
        assertThrows(IllegalArgumentException.class, () -> sessions.findAll(0, 101));
    }
}
