package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.InterviewKnowledgeMasteryEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewReportEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewSessionEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewSessionJpaRepository;
import com.cyong.myagent.infrastructure.persistence.InterviewTurnEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewTurnJpaRepository;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.eq;

class InterviewSessionServiceTest {

    private final Map<String, InterviewSessionEntity> sessions = new HashMap<>();
    private final List<InterviewTurnEntity> turns = new ArrayList<>();
    private InterviewQuestion question;
    private InterviewSessionService service;
    private InterviewAnswerEvaluator answerEvaluator;
    private InterviewReportService reportService;
    private InterviewKnowledgeMasteryService masteryService;
    private InterviewQuestionSelector questionSelector;

    @BeforeEach
    void setUp() {
        InterviewSessionJpaRepository sessionRepository = mock(InterviewSessionJpaRepository.class);
        InterviewTurnJpaRepository turnRepository = mock(InterviewTurnJpaRepository.class);
        QuestionRepository questionRepository = mock(QuestionRepository.class);
        questionSelector = mock(InterviewQuestionSelector.class);
        answerEvaluator = mock(InterviewAnswerEvaluator.class);
        masteryService = mock(InterviewKnowledgeMasteryService.class);
        reportService = mock(InterviewReportService.class);

        question = new InterviewQuestion(
                "java-basic-1", 1, "java-basic", "HashMap 的底层结构", "Java 集合", "中等",
                List.of("集合"), List.of("HashMap", "数组", "链表"),
                "HashMap 使用哈希表存储键值对。", "HashMap 通过数组、链表或红黑树保存键值对。"
        );

        given(sessionRepository.save(any(InterviewSessionEntity.class)))
                .willAnswer(invocation -> {
                    InterviewSessionEntity entity = invocation.getArgument(0);
                    sessions.put(entity.getId(), entity);
                    return entity;
                });
        given(sessionRepository.findById(anyString()))
                .willAnswer(invocation -> Optional.ofNullable(sessions.get(invocation.getArgument(0))));
        given(turnRepository.save(any(InterviewTurnEntity.class)))
                .willAnswer(invocation -> {
                    InterviewTurnEntity entity = invocation.getArgument(0);
                    turns.removeIf(item -> item.getId().equals(entity.getId()));
                    turns.add(entity);
                    return entity;
                });
        given(turnRepository.findBySessionIdOrderBySequenceNoAsc(anyString()))
                .willAnswer(invocation -> turns.stream()
                        .filter(item -> item.getSessionId().equals(invocation.getArgument(0)))
                        .sorted(java.util.Comparator.comparingInt(InterviewTurnEntity::getSequenceNo))
                        .toList());
        given(turnRepository.findFirstBySessionIdOrderBySequenceNoDesc(anyString()))
                .willAnswer(invocation -> turns.stream()
                        .filter(item -> item.getSessionId().equals(invocation.getArgument(0)))
                        .max(java.util.Comparator.comparingInt(InterviewTurnEntity::getSequenceNo)));
        given(questionRepository.findAll()).willReturn(List.of(question));
        given(questionRepository.findById(question.id())).willReturn(Optional.of(question));
        given(questionSelector.retrieveCandidates(any(InterviewQuestionSelector.SelectionCriteria.class)))
                .willReturn(List.of(question));
        given(questionSelector.select(any(InterviewQuestionSelector.SelectionCriteria.class), anyList()))
                .willReturn(question);
        given(reportService.generate(any(InterviewSessionEntity.class), anyList()))
                .willReturn(new InterviewReport(
                        "report-1", "session-1", BigDecimal.valueOf(80), Map.of(),
                        List.of(), List.of(), List.of(), "继续练习。", List.of(), Instant.now()));

        AtomicInteger evaluations = new AtomicInteger();
        given(answerEvaluator.evaluate(any(InterviewQuestion.class), anyString(), anyString()))
                .willAnswer(invocation -> evaluation(evaluations.incrementAndGet()));

        service = new InterviewSessionService(
                sessionRepository, turnRepository, questionRepository, questionSelector,
                answerEvaluator, masteryService, reportService,
                new InterviewJsonCodec(new ObjectMapper()), new ObjectMapper(), null, null
        );
    }

    @Test
    void weakFinalMockAnswerCompletesTheInterview() {
        InterviewSessionView created = service.create("Java 后端开发", "Java 集合", "中等", 1);

        InterviewAnswerResult first = service.submitAnswer(created.id(), "HashMap 使用数组保存数据。");

        assertTrue(first.completed());
        assertFalse(first.evaluation().needsFollowUp());
        assertEquals(List.of("红黑树"), first.evaluation().missingKnowledgePoints());
        verify(reportService).generate(any(InterviewSessionEntity.class), anyList());
    }

    @Test
    void weakMockAnswerSelectsAnotherTopicWithoutSearchingForTheMissingPoint() {
        String direction = "Java 集合、MySQL";
        InterviewSessionView created = service.create("Java 后端开发", direction, "中等", 2);
        var other = InterviewQuestionReviewServiceTest.question("next");
        var nextCriteria = new InterviewQuestionSelector.SelectionCriteria(
                "Java 后端开发", direction, "中等", java.util.Set.of(question.id()), List.of(), question.category());
        given(questionSelector.select(eq(nextCriteria), anyList())).willReturn(other);
        service.submitAnswer(created.id(), "HashMap 使用数组保存数据。");
        var next = service.next(created.id());
        assertEquals(other.id(), next.currentQuestion().knowledgeId());
        assertFalse(next.currentQuestion().followUp());
        verify(questionSelector).retrieveCandidates(nextCriteria);
    }

    @Test
    void shouldStopAfterTwoFollowUpsEvenWhenEvaluatorStillRequestsMore() {
        given(questionSelector.reviewPlan(1)).willReturn(List.of(question));
        InterviewSessionView created = service.createReview(1);
        service.submitAnswer(created.id(), "HashMap 使用数组保存数据。");
        service.next(created.id());
        service.submitAnswer(created.id(), "补充链表处理冲突。");
        service.next(created.id());

        InterviewAnswerResult result = service.submitAnswer(created.id(), "补充红黑树优化查询。");

        assertTrue(result.completed());
        assertEquals("COMPLETED", result.session().status());
        assertFalse(result.evaluation().needsFollowUp());
        assertTrue(result.evaluation().scoreReason().contains("最多 2 次追问"));
        verify(reportService).generate(any(InterviewSessionEntity.class), anyList());
    }

    private InterviewEvaluation evaluation(int call) {
        return new InterviewEvaluation(
                call == 1 ? 60 : 78,
                70, 55, 50, 80,
                List.of("数组"), List.of("红黑树"), List.of(),
                List.of("补充冲突处理和扩容机制。"), "本轮覆盖不完整。",
                List.of("没有解释红黑树的作用。"), "HashMap 使用数组、链表和红黑树。", true,
                "请解释 HashMap 的扩容机制。", List.of(question.id())
        );
    }

    @Test
    void followUpAndDuplicateSubmissionDoNotAdvanceScheduleAgain() {
        given(questionSelector.reviewPlan(1)).willReturn(List.of(question));
        var created = service.createReview(1);
        service.submitAnswer(created.id(), "数组");
        assertThrows(InterviewSessionStateException.class, () -> service.submitAnswer(created.id(), "重复请求"));
        service.next(created.id());
        service.submitAnswer(created.id(), "链表和红黑树");
        verify(masteryService, times(1)).recordReview(eq(question), any(), any());
        verify(masteryService, times(2)).record(eq(question), anyString(), any(), any());
    }

    @Test
    void dailyReviewPersistsPlanAndSelectsNextFromIt() {
        var other = InterviewQuestionReviewServiceTest.question("q2");
        given(questionSelector.reviewPlan(5)).willReturn(List.of(question, other));
        var created = service.createReview(5);
        assertEquals("DAILY_REVIEW", created.trainingMode());
        assertEquals(2, created.totalQuestions());
        assertTrue(sessions.get(created.id()).getReviewQuestionIdsJson().contains("q2"));
        given(answerEvaluator.evaluate(any(), anyString(), anyString()))
                .willReturn(Sm2SchedulerTest.evaluation(85, List.of()));
        service.submitAnswer(created.id(), "主问题完整回答");
        given(questionSelector.selectPlanned(List.of(question.id(), other.id()), java.util.Set.of(question.id())))
                .willReturn(other);
        var next = service.next(created.id());
        assertEquals(other.id(), next.currentQuestion().knowledgeId());
        verify(questionSelector, never()).select(any(), anyList());
    }

    @Test
    void emptyDueQueueDoesNotCreateSessionOrFallbackToNewQuestions() {
        given(questionSelector.reviewPlan(5)).willReturn(List.of());
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.createReview(5));
        assertTrue(sessions.isEmpty());
        verify(questionSelector, never()).select(any(), anyList());
    }
}
