package com.cyong.myagent.controller;

import com.cyong.myagent.application.GeneratedKnowledgeReview;
import com.cyong.myagent.application.GeneratedKnowledgeService;
import com.cyong.myagent.application.KnowledgeReviewStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GeneratedKnowledgeController.class)
class GeneratedKnowledgeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GeneratedKnowledgeService generatedKnowledgeService;

    @Test
    void shouldListPendingKnowledge() throws Exception {
        given(generatedKnowledgeService.findByStatus(KnowledgeReviewStatus.PENDING_REVIEW))
                .willReturn(List.of(review(KnowledgeReviewStatus.PENDING_REVIEW)));

        mockMvc.perform(get("/api/knowledge/generated/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("ai-generated-test"))
                .andExpect(jsonPath("$[0].status").value("PENDING_REVIEW"));
    }

    @Test
    void shouldApprovePendingKnowledge() throws Exception {
        given(generatedKnowledgeService.approve("ai-generated-test", "reviewer-a"))
                .willReturn(review(KnowledgeReviewStatus.APPROVED));

        mockMvc.perform(post("/api/knowledge/generated/{id}/approve", "ai-generated-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewer\":\"reviewer-a\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(generatedKnowledgeService).approve("ai-generated-test", "reviewer-a");
    }

    @Test
    void shouldRejectBlankReviewer() throws Exception {
        mockMvc.perform(post("/api/knowledge/generated/{id}/reject", "ai-generated-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reviewer\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    private GeneratedKnowledgeReview review(KnowledgeReviewStatus status) {
        return new GeneratedKnowledgeReview(
                "ai-generated-test",
                "新的 Java 问题",
                "Java 基础",
                "简短回答",
                "详细回答",
                List.of("AI生成"),
                List.of("Java"),
                status,
                Instant.parse("2026-08-24T04:00:00Z"),
                status == KnowledgeReviewStatus.PENDING_REVIEW ? null : "reviewer-a",
                status == KnowledgeReviewStatus.PENDING_REVIEW ? null : Instant.parse("2026-08-24T05:00:00Z")
        );
    }
}
