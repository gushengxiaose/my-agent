package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.infrastructure.persistence.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class InterviewReviewPersistenceTest {
    @Autowired InterviewQuestionReviewService reviews;
    @Autowired InterviewQuestionReviewStateJpaRepository states;
    @Autowired InterviewKnowledgeMasteryService mastery;
    @Autowired InterviewKnowledgeMasteryJpaRepository knowledge;
    @Autowired InterviewSessionService sessions;
    @Autowired InterviewSessionJpaRepository sessionRepository;
    @Autowired QuestionRepository questions;
    @Autowired EntityManager entityManager;

    @Test
    void keepsKnowledgePointStatsButOnlyOneReviewAndUsesInclusiveDueBoundary() {
        var question = questions.findAll().get(0);
        var time = Instant.parse("2026-09-17T03:00:00Z");
        var evaluation = Sm2SchedulerTest.evaluation(85, List.of());
        mastery.record(question, evaluation, time);
        var first = mastery.recordReview(question, evaluation, time);
        entityManager.flush();
        entityManager.clear();
        assertTrue(knowledge.findAll().stream().anyMatch(row -> row.getKnowledgeId().equals(question.id())));
        assertEquals(1, states.findAll().stream().filter(row -> row.getQuestionId().equals(question.id())).count());
        assertFalse(reviews.findDueQuestionIds(first.nextReviewAt().minusSeconds(1)).contains(question.id()));
        assertTrue(reviews.findDueQuestionIds(first.nextReviewAt()).contains(question.id()));
        var early = reviews.record(question, evaluation, time.plusSeconds(60));
        assertEquals(1, early.repetitions());
        var second = reviews.record(question, evaluation, first.nextReviewAt());
        entityManager.flush();
        entityManager.clear();
        assertEquals(6, states.findById(question.id()).orElseThrow().getIntervalDays());
        assertEquals(first.nextReviewAt().plusSeconds(6 * 86400), second.nextReviewAt());
    }

    @Test
    void createsPersistentDailyReviewAndCompletesEvaluationReportLoop() {
        states.deleteAll();
        var question = questions.findAll().get(0);
        reviews.record(question, Sm2SchedulerTest.evaluation(85, List.of()), Instant.parse("2020-01-01T00:00:00Z"));
        var created = sessions.createReview(5);
        assertEquals(1, created.totalQuestions());
        assertEquals("DAILY_REVIEW", created.trainingMode());
        entityManager.flush();
        entityManager.clear();
        assertTrue(sessionRepository.findById(created.id()).orElseThrow().getReviewQuestionIdsJson().contains(question.id()));
        assertEquals("DAILY_REVIEW", sessions.findById(created.id()).trainingMode());
        // The deterministic evaluator checks explicit coverage. Include all rubric
        // points so this persistence test exercises a successful scheduled review.
        String completeAnswer = question.shortAnswer() + "\n" + question.detailedAnswer()
                + "\n" + String.join("，", question.tags()) + "，" + String.join("，", question.keywords());
        var result = sessions.submitAnswer(created.id(), completeAnswer);
        assertNotNull(result.review());
        assertEquals(2, result.review().repetitions());
        Instant nextDue = result.review().nextReviewAt();
        for (int followUp = 0; followUp < 2 && !result.completed(); followUp++) {
            var current = sessions.next(created.id());
            assertTrue(current.currentQuestion().followUp());
            result = sessions.submitAnswer(created.id(), completeAnswer);
            assertNull(result.review());
        }
        assertTrue(result.completed());
        entityManager.flush();
        entityManager.clear();
        assertEquals(nextDue, states.findById(question.id()).orElseThrow().getNextReviewAt());
        assertFalse(reviews.findDueQuestions().stream().anyMatch(card -> card.question().id().equals(question.id())));
        assertFalse(sessions.report(created.id()).turns().isEmpty());
    }
}
