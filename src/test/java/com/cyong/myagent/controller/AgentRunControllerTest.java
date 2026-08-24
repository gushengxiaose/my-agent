package com.cyong.myagent.controller;

import com.cyong.myagent.application.AgentRunDetail;
import com.cyong.myagent.application.AgentRunService;
import com.cyong.myagent.application.AgentRunStatus;
import com.cyong.myagent.application.AgentRunStepDetail;
import com.cyong.myagent.application.AgentStepStatus;
import com.cyong.myagent.application.AgentToolRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.verify;

@WebMvcTest(AgentRunController.class)
class AgentRunControllerTest {

    private static final String RUN_ID = "run-1";
    private static final Instant NOW = Instant.parse("2026-08-22T04:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AgentRunService agentRunService;

    @MockitoBean
    private AgentToolRegistry agentToolRegistry;

    @Test
    void shouldListRegisteredTools() throws Exception {
        given(agentToolRegistry.list()).willReturn(List.of(
                new AgentToolRegistry.AgentToolDescriptor("interview_question", "查询 Java 面试题知识库"),
                new AgentToolRegistry.AgentToolDescriptor("time_query", "查询当前本地时间")
        ));

        mockMvc.perform(get("/api/agent/tools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("interview_question"))
                .andExpect(jsonPath("$[0].description").value("查询 Java 面试题知识库"))
                .andExpect(jsonPath("$[1].name").value("time_query"));
    }

    @Test
    void shouldReturnRunDetails() throws Exception {
        given(agentRunService.findById(RUN_ID)).willReturn(new AgentRunDetail(
                RUN_ID,
                "conversation-1",
                "interview",
                "HashMap 是什么？",
                AgentRunStatus.SUCCEEDED,
                NOW,
                NOW.plusMillis(12),
                12L,
                null,
                null,
                List.of(new AgentRunStepDetail(
                        1L,
                        1,
                        "tool",
                        "interview_question",
                        AgentStepStatus.SUCCEEDED,
                        NOW,
                        NOW.plusMillis(12),
                        12L,
                        "命中题库",
                        null
                ))
        ));

        mockMvc.perform(get("/api/agent/runs/{runId}", RUN_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(RUN_ID))
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.steps[0].name").value("interview_question"))
                .andExpect(jsonPath("$.steps[0].status").value("SUCCEEDED"));
    }

    @Test
    void shouldReturnOnlineMetrics() throws Exception {
        given(agentRunService.metrics()).willReturn(new com.cyong.myagent.application.AgentRunMetrics(
                10, 9, 1, 0.9,
                8, 8, 6, 0.75,
                3, 0.375,
                8, 7, 0.875,
                4, 3, 0.75,
                420L
        ));

        mockMvc.perform(get("/api/agent/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRuns").value(10))
                .andExpect(jsonPath("$.measuredRuns").value(8))
                .andExpect(jsonPath("$.groundedInterviewRate").value(0.75))
                .andExpect(jsonPath("$.toolSuccessRate").value(0.875))
                .andExpect(jsonPath("$.averageDurationMs").value(420));
    }

    @Test
    void shouldRecordFeedback() throws Exception {
        mockMvc.perform(post("/api/agent/runs/{runId}/feedback", RUN_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"helpful\":true}"))
                .andExpect(status().isOk());

        verify(agentRunService).recordFeedback(RUN_ID, true);
    }

    @Test
    void shouldRejectFeedbackWithoutHelpfulValue() throws Exception {
        mockMvc.perform(post("/api/agent/runs/{runId}/feedback", RUN_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
