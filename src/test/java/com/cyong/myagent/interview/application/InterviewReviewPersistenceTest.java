package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.infrastructure.persistence.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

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
    @MockitoBean ResumeScenarioQuestionGenerator scenarios;

    @Test
    void scoresResumeScenarioOutsideTheBankAndIncludesItInTheFinalReport() {
        String resume = "负责 RabbitMQ 消费去重和失败重试";
        String prompt = "假设 RabbitMQ 消费者提交数据库事务后未发送 ACK，消息被再次投递。你如何避免重复扣款？";
        var question = new com.cyong.myagent.domain.InterviewQuestion(
                "resume-scenario-test", 1, ResumeScenarioQuestionGenerator.SOURCE, prompt,
                "RabbitMQ", "中等", List.of(), List.of("幂等键", "事务"),
                "幂等键、事务", "将幂等记录和扣款放入同一个事务，提交后再确认消息。", true);
        when(scenarios.generate(eq(resume), any(), anyList())).thenReturn(Optional.of(question));

        var session = sessions.create("Java 后端", "Java 集合", "中等", 2, resume);
        assertTrue(sessions.submitAnswer(session.id(), "不知道").canContinue());
        entityManager.flush();
        entityManager.clear();

        var next = sessions.next(session.id());
        assertEquals(prompt, next.currentQuestion().questionText());
        assertFalse(next.currentQuestion().followUp());
        assertTrue(questions.findById(question.id()).isEmpty());
        entityManager.flush();
        entityManager.clear();

        var result = sessions.submitAnswer(session.id(), "数据库使用唯一幂等键，将扣款与幂等记录写入同一事务。");
        assertTrue(result.completed());
        assertNull(result.review());
        assertTrue(result.evaluation().coveredKnowledgePoints().containsAll(question.keywords()));
        assertEquals(prompt, sessions.report(session.id()).turns().get(1).questionText());
        assertTrue(states.findById(question.id()).isEmpty());
    }

    @Test
    void usesBankWhenScenarioGenerationIsUnavailable() {
        String resume = "负责 RabbitMQ 消费去重";
        when(scenarios.generate(eq(resume), any(), anyList())).thenReturn(Optional.empty());
        var session = sessions.create("Java 后端", "Java 集合、MySQL", "中等", 2, resume);
        sessions.submitAnswer(session.id(), "不知道");

        var next = sessions.next(session.id());
        assertTrue(questions.findById(next.currentQuestion().knowledgeId()).isPresent());
        assertNotEquals(session.currentQuestion().knowledgeId(), next.currentQuestion().knowledgeId());
        verify(scenarios).generate(eq(resume), any(), anyList());
    }

    @Test
    void keepsKnowledgePointStatsButOnlyOneReviewAndUsesInclusiveDueBoundary() {
        var question = questions.findAll().get(0);
        var time = Instant.parse("2026-09-17T03:00:00Z");
        var evaluation = new com.cyong.myagent.interview.domain.InterviewEvaluation(
                85, 85, 85, 85, 85, InterviewEvaluationSupport.focusKnowledgePoints(question, question.title()),
                List.of(), List.of(), List.of(), false, "", List.of(question.id()));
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
