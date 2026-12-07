package com.cyong.myagent.application;

import com.cyong.myagent.infrastructure.persistence.AgentRunEntity;
import com.cyong.myagent.infrastructure.persistence.AgentRunRepository;
import com.cyong.myagent.infrastructure.persistence.AgentRunStepEntity;
import com.cyong.myagent.infrastructure.persistence.AgentRunStepRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AgentRunServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-22T04:00:00Z");

    private AgentRunRepository runRepository;
    private AgentRunStepRepository stepRepository;
    private AgentRunService service;

    @BeforeEach
    void setUp() {
        runRepository = mock(AgentRunRepository.class);
        stepRepository = mock(AgentRunStepRepository.class);
        given(runRepository.save(org.mockito.ArgumentMatchers.any(AgentRunEntity.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        given(stepRepository.save(org.mockito.ArgumentMatchers.any(AgentRunStepEntity.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        service = new AgentRunService(
                runRepository,
                stepRepository,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldRecordSuccessfulStepAndCompleteRun() {
        AgentRunContext context = service.start("conversation-1", "interview", "HashMap 是什么？");

        String answer = service.executeStep(context, "tool", "interview_question", () -> "matched");
        service.succeed(context);

        assertEquals("matched", answer);
        verify(runRepository).save(org.mockito.ArgumentMatchers.any(AgentRunEntity.class));
        verify(stepRepository, org.mockito.Mockito.times(2))
                .save(org.mockito.ArgumentMatchers.any(AgentRunStepEntity.class));
    }

    @Test
    void shouldRecordFailedStepAndRethrowOriginalException() {
        AgentRunContext context = service.start("conversation-1", "interview", "HashMap 是什么？");

        IllegalStateException error = new IllegalStateException("模型超时");

        try {
            service.executeStep(context, "model", "qwen_chat", () -> {
                throw error;
            });
        } catch (IllegalStateException actual) {
            assertEquals(error, actual);
        }

        verify(stepRepository, org.mockito.Mockito.times(2))
                .save(org.mockito.ArgumentMatchers.any(AgentRunStepEntity.class));
    }

    @Test
    void shouldCalculateMetricsFromCompletedRunsAndActualToolSteps() {
        AgentRunEntity groundedRun = AgentRunEntity.running(
                "run-grounded", "conversation-1", "interview", "HashMap 是什么？", NOW
        );
        groundedRun.recordQualitySignals(true, false);
        groundedRun.finish(AgentRunStatus.SUCCEEDED, NOW.plusMillis(120), 120, null, null);

        AgentRunEntity generatedRun = AgentRunEntity.running(
                "run-generated", "conversation-2", "interview", "JVM 是什么？", NOW
        );
        generatedRun.recordQualitySignals(false, true);
        generatedRun.finish(AgentRunStatus.SUCCEEDED, NOW.plusMillis(80), 80, null, null);
        generatedRun.recordFeedback(true, NOW.plusMillis(100));

        AgentRunEntity failedRun = AgentRunEntity.running(
                "run-failed", "conversation-3", "general", "请求", NOW
        );
        failedRun.finish(AgentRunStatus.FAILED, NOW.plusMillis(30), 30,
                "AGENT_EXECUTION_FAILED", "模型超时");

        AgentRunStepEntity successfulTool = AgentRunStepEntity.running(
                "run-grounded", 1, "tool", "interview_question", NOW
        );
        successfulTool.complete(NOW.plusMillis(20), 20, "命中题库");
        AgentRunStepEntity failedTool = AgentRunStepEntity.running(
                "run-generated", 1, "tool", "interview_question", NOW
        );
        failedTool.fail(NOW.plusMillis(40), 40, "工具异常");

        var aggregates = mock(AgentRunRepository.Metrics.class);
        given(aggregates.getTotalRuns()).willReturn(3L);
        given(aggregates.getSucceededRuns()).willReturn(2L);
        given(aggregates.getFailedRuns()).willReturn(1L);
        given(aggregates.getMeasuredRuns()).willReturn(2L);
        given(aggregates.getInterviewRuns()).willReturn(2L);
        given(aggregates.getGroundedInterviewRuns()).willReturn(1L);
        given(aggregates.getGeneratedRuns()).willReturn(1L);
        given(aggregates.getRatedRuns()).willReturn(1L);
        given(aggregates.getPositiveRatings()).willReturn(1L);
        given(aggregates.getAverageDuration()).willReturn(230.0 / 3);
        var tools = mock(AgentRunStepRepository.Metrics.class);
        given(tools.getTotalTools()).willReturn(2L);
        given(tools.getSucceededTools()).willReturn(1L);
        given(runRepository.aggregateMetrics()).willReturn(aggregates);
        given(stepRepository.aggregateMetrics()).willReturn(tools);

        AgentRunMetrics metrics = service.metrics();

        assertEquals(3, metrics.totalRuns());
        assertEquals(2, metrics.succeededRuns());
        assertEquals(2, metrics.measuredRuns());
        assertEquals(2, metrics.interviewRuns());
        assertEquals(1, metrics.groundedInterviewRuns());
        assertEquals(0.5, metrics.groundedInterviewRate());
        assertEquals(1, metrics.aiGeneratedRuns());
        assertEquals(0.5, metrics.aiGeneratedRate());
        assertEquals(2, metrics.toolRuns());
        assertEquals(1, metrics.successfulToolRuns());
        assertEquals(0.5, metrics.toolSuccessRate());
        assertEquals(1, metrics.ratedRuns());
        assertEquals(1, metrics.positiveRatings());
        assertEquals(1.0, metrics.feedbackHelpfulRate());
        assertEquals(76, metrics.averageDurationMs());
    }

    @Test
    void shouldRecordUserFeedbackForExistingRun() {
        AgentRunEntity run = AgentRunEntity.running(
                "run-feedback", "conversation-1", "interview", "HashMap 是什么？", NOW
        );
        given(runRepository.findById("run-feedback")).willReturn(Optional.of(run));

        service.recordFeedback("run-feedback", false);

        assertEquals(0, run.getFeedbackScore());
        verify(runRepository).save(run);
    }

    @Test
    void shouldRefreshRuntimeReportWhenRunCompletes() {
        AgentRunMetricsReportWriter reportWriter = mock(AgentRunMetricsReportWriter.class);
        AgentRunService serviceWithReportWriter = new AgentRunService(
                runRepository,
                stepRepository,
                Clock.fixed(NOW, ZoneOffset.UTC),
                reportWriter
        );
        AgentRunEntity run = AgentRunEntity.running(
                "run-report", "conversation-1", "interview", "HashMap 是什么？", NOW
        );
        AgentRunContext context = new AgentRunContext(
                "run-report", "conversation-1", "interview", NOW
        );
        given(runRepository.findById("run-report")).willReturn(Optional.of(run));
        given(runRepository.findAll()).willReturn(List.of(run));
        given(stepRepository.findAll()).willReturn(List.of());

        serviceWithReportWriter.succeed(context);
        org.mockito.Mockito.verifyNoInteractions(reportWriter);
        serviceWithReportWriter.flushMetricsSnapshot();

        verify(reportWriter).write(org.mockito.ArgumentMatchers.any(AgentRunMetrics.class));
    }
}
