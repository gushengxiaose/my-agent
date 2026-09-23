package com.cyong.myagent.controller;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.application.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InterviewReviewController.class)
class InterviewReviewControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean InterviewQuestionReviewService service;

    @Test
    void returnsDueCardWithStableIdAndSchedule() throws Exception {
        var now = Instant.parse("2026-09-17T03:00:00Z");
        var question = new InterviewQuestion("java-1", 1, "java", "HashMap 原理", "Java 集合", "中等",
                List.of(), List.of(), "答案", "详细答案");
        var snapshot = new QuestionReviewSnapshot(question.id(), 2, 6, new BigDecimal("2.50"),
                now, now.minusSeconds(6 * 86400), 4, 0);
        given(service.findDueQuestions()).willReturn(List.of(new InterviewReviewCard(question, snapshot, 0)));
        mvc.perform(get("/api/interview/reviews/due")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].question.id").value("java-1"))
                .andExpect(jsonPath("$[0].review.intervalDays").value(6))
                .andExpect(jsonPath("$[0].review.nextReviewAt").value(now.toString()));
    }

    @Test
    void emptyDueQueueReturnsEmptyList() throws Exception {
        given(service.findDueQuestions()).willReturn(List.of());
        mvc.perform(get("/api/interview/reviews/due")).andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}
