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
}
