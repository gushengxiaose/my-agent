package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.InterviewQuestionReviewStateEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewQuestionReviewStateJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InterviewQuestionReviewServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-17T03:00:00Z");
    private InterviewQuestionReviewStateJpaRepository repository;
    private QuestionRepository questions;
    private InterviewQuestionReviewService service;
    private final InterviewQuestion question = question("q1");

    @BeforeEach
    void setUp() {
        repository = mock(InterviewQuestionReviewStateJpaRepository.class);
        questions = mock(QuestionRepository.class);
        service = new InterviewQuestionReviewService(repository, questions, Clock.fixed(NOW, ZoneOffset.UTC));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void recordsOneStatePerQuestionInsteadOfPerKnowledgePoint() {
        var first = service.record(question, Sm2SchedulerTest.evaluation(85, List.of()), NOW);
        assertEquals(question.id(), first.questionId());
        assertEquals(1, first.repetitions());
        assertEquals(1, first.intervalDays());
        verify(repository, times(1)).save(any());
    }

    @Test
    void earlyPracticeDoesNotAdvanceAndExactDueTimeDoes() {
        var state = new InterviewQuestionReviewStateEntity(question.id());
        state.apply(Sm2Scheduler.schedule(new Sm2Scheduler.State(0, 0, new BigDecimal("2.50")), 4, NOW));
        when(repository.findById(question.id())).thenReturn(Optional.of(state));
        var early = service.record(question, Sm2SchedulerTest.evaluation(95, List.of()), NOW.plusSeconds(60));
        assertEquals(1, early.repetitions());
        assertEquals(NOW.plusSeconds(86400), early.nextReviewAt());
        verify(repository, never()).save(any());
        var due = service.record(question, Sm2SchedulerTest.evaluation(85, List.of()), early.nextReviewAt());
        assertEquals(2, due.repetitions());
        assertEquals(6, due.intervalDays());
        verify(repository).save(state);
    }

    @Test
    void recordsFailureAndSchedulesTomorrow() {
        var result = service.record(question, Sm2SchedulerTest.evaluation(50, List.of()), NOW);
        assertEquals(0, result.repetitions());
        assertEquals(1, result.lapseCount());
        assertEquals(NOW.plusSeconds(86400), result.nextReviewAt());
        assertTrue(result.easeFactor().compareTo(new BigDecimal("2.50")) < 0);
    }

    @Test
    void dueCardsExcludeUnpublishedIdsAndOrderByDueThenLapses() {
        var older = due("q1", NOW.minusSeconds(86400), 0);
        var moreLapses = due("q2", NOW, 3);
        var fewerLapses = due("q3", NOW, 1);
        var removed = due("unpublished", NOW.minusSeconds(172800), 0);
        when(questions.findAll()).thenReturn(List.of(question("q1"), question("q2"), question("q3")));
        when(repository.findAllByNextReviewAtLessThanEqualOrderByNextReviewAtAsc(NOW))
                .thenReturn(List.of(fewerLapses, removed, moreLapses, older));
        var cards = service.findDueQuestions();
        assertEquals(List.of("q1", "q2", "q3"), cards.stream().map(card -> card.question().id()).toList());
        assertEquals(1, cards.get(0).overdueDays());
        verify(repository).findAllByNextReviewAtLessThanEqualOrderByNextReviewAtAsc(NOW);
    }

    private InterviewQuestionReviewStateEntity due(String id, Instant due, int lapses) {
        var state = new InterviewQuestionReviewStateEntity(id);
        for (int i = 0; i < lapses; i++) {
            state.apply(new Sm2Scheduler.Schedule(0, 1, new BigDecimal("2.50"), due, due.minusSeconds(86400), 0));
        }
        state.apply(new Sm2Scheduler.Schedule(1, 1, new BigDecimal("2.50"), due, due.minusSeconds(86400), 4));
        return state;
    }

    static InterviewQuestion question(String id) {
        return new InterviewQuestion(id, 1, "test", "HashMap 结构", "Java 集合", "中等",
                List.of("集合"), List.of("数组", "链表", "红黑树"), "标准答案", "标准详细答案");
    }
}
