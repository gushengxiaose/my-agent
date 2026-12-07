package com.cyong.myagent.controller;

import com.cyong.myagent.interview.application.InterviewAnswerResult;
import com.cyong.myagent.interview.application.InterviewQuestionView;
import com.cyong.myagent.interview.application.InterviewReport;
import com.cyong.myagent.interview.application.InterviewSessionService;
import com.cyong.myagent.interview.application.InterviewSessionView;
import com.cyong.myagent.interview.application.InterviewTurnView;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InterviewSessionController.class)
class InterviewSessionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InterviewSessionService interviewSessionService;

    @Test
    void shouldCreateInterviewSession() throws Exception {
        given(interviewSessionService.create("Java 后端开发", "Java 并发", "中等", 3))
                .willReturn(sessionView("WAITING_FOR_ANSWER"));

        mockMvc.perform(post("/api/interview/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetRole": "Java 后端开发",
                                  "direction": "Java 并发",
                                  "difficulty": "中等",
                                  "totalQuestions": 3
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_FOR_ANSWER"))
                .andExpect(jsonPath("$.currentQuestion.questionText").value("HashMap 的底层结构是什么？"));
    }

    @Test
    void shouldOmitFeedbackDuringMockInterview() throws Exception {
        var evaluation = sampleEvaluation();
        given(interviewSessionService.submitAnswer("session-1", "HashMap 使用数组存储。"))
                .willReturn(new InterviewAnswerResult(
                        sessionView("WAITING_FOR_ANSWER"), turnView(evaluation), evaluation,
                        false, true, "run-1", null));

        mockMvc.perform(post("/api/interview/sessions/session-1/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answer\":\"HashMap 使用数组存储。\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluation").doesNotExist())
                .andExpect(jsonPath("$.turn").doesNotExist())
                .andExpect(jsonPath("$.review").doesNotExist())
                .andExpect(jsonPath("$.canContinue").value(true))
                .andExpect(jsonPath("$.retryRequired").value(false));
    }

    @Test
    void shouldSignalRetryWithoutReturningFallbackScoreInMockInterview() throws Exception {
        var evaluation = sampleEvaluation().withSource(
                com.cyong.myagent.interview.domain.EvaluationSource.FALLBACK, "模型不可用");
        given(interviewSessionService.submitAnswer("session-1", "HashMap 使用数组存储。"))
                .willReturn(new InterviewAnswerResult(sessionView("WAITING_FOR_ANSWER"),
                        turnView(evaluation), evaluation, false, false, "run-1", null));

        mockMvc.perform(post("/api/interview/sessions/session-1/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answer\":\"HashMap 使用数组存储。\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluation").doesNotExist())
                .andExpect(jsonPath("$.canContinue").value(false))
                .andExpect(jsonPath("$.retryRequired").value(true));
    }

    private InterviewEvaluation sampleEvaluation() {
        return new InterviewEvaluation(
                82, 85, 80, 75, 90,
                List.of("数组"), List.of("红黑树"), List.of(),
                List.of("补充红黑树转换条件。"), true,
                "请继续说明树化条件。", List.of("java-basic-1"));
    }

    @Test
    void shouldReturnEvaluationForDailyReview() throws Exception {
        var evaluation = sampleEvaluation();
        given(interviewSessionService.submitAnswer("session-1", "HashMap 使用数组存储。"))
                .willReturn(new InterviewAnswerResult(
                        sessionView("FOLLOW_UP", "DAILY_REVIEW"), turnView(evaluation), evaluation,
                        false, true, "run-1", null));

        mockMvc.perform(post("/api/interview/sessions/session-1/answer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answer\":\"HashMap 使用数组存储。\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evaluation.totalScore").value(82))
                .andExpect(jsonPath("$.evaluation.missingKnowledgePoints[0]").value("红黑树"))
                .andExpect(jsonPath("$.runId").value("run-1"));

        verify(interviewSessionService).submitAnswer("session-1", "HashMap 使用数组存储。");
    }

    @Test
    void shouldReturnReport() throws Exception {
        given(interviewSessionService.report("session-1"))
                .willReturn(new InterviewReport(
                        "report-1", "session-1", BigDecimal.valueOf(82),
                        Map.of("Java 集合", 82.0), List.of("红黑树"),
                        List.of("MISSING_KNOWLEDGE"), List.of("红黑树"),
                        "继续练习。", List.of(), Instant.parse("2026-08-25T00:00:00Z")));

        mockMvc.perform(get("/api/interview/sessions/session-1/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalScore").value(82))
                .andExpect(jsonPath("$.weakKnowledgePoints[0]").value("红黑树"))
                .andExpect(jsonPath("$.domainScores['Java 集合']").value(82.0));
    }

    private InterviewSessionView sessionView(String status) {
        return sessionView(status, "MOCK_INTERVIEW");
    }

    private InterviewSessionView sessionView(String status, String trainingMode) {
        return new InterviewSessionView(
                "session-1", "Java 后端开发", "Java 并发", "中等", status,
                1, 3, 0, 0,
                new InterviewQuestionView("java-basic-1", "HashMap", "Java 集合", "中等",
                        "HashMap 的底层结构是什么？", null, false),
                null, Instant.parse("2026-08-25T00:00:00Z"),
                Instant.parse("2026-08-25T00:00:00Z"), null, trainingMode);
    }

    @Test
    void createsDueReviewThroughExistingSessionApi() throws Exception {
        given(interviewSessionService.createReview(5)).willReturn(sessionView("WAITING_FOR_ANSWER"));
        mockMvc.perform(post("/api/interview/sessions/review").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limit\":5}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currentQuestion.knowledgeId").value("java-basic-1"));
        verify(interviewSessionService).createReview(5);
    }

    @Test
    void rejectsInvalidReviewSize() throws Exception {
        for (String body : List.of("{\"limit\":0}", "{\"limit\":21}", "{}")) {
            mockMvc.perform(post("/api/interview/sessions/review").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void emptyQueueIsConflictInsteadOfRandomQuestion() throws Exception {
        given(interviewSessionService.createReview(5)).willThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "当前没有到期题目"));
        mockMvc.perform(post("/api/interview/sessions/review").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limit\":5}"))
                .andExpect(status().isConflict());
    }

    private InterviewTurnView turnView(InterviewEvaluation evaluation) {
        return new InterviewTurnView(
                "turn-1", 1, "java-basic-1", "HashMap", "HashMap 的底层结构是什么？",
                "Java 集合", "中等", false, "HashMap 使用数组存储。", "EVALUATED",
                evaluation, Instant.parse("2026-08-25T00:00:00Z"),
                Instant.parse("2026-08-25T00:00:01Z"), Instant.parse("2026-08-25T00:00:01Z"));
    }
}
