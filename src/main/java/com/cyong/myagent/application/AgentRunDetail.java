package com.cyong.myagent.application;

import java.time.Instant;
import java.util.List;

public record AgentRunDetail(
        String id,
        String conversationId,
        String mode,
        String userMessage,
        AgentRunStatus status,
        Instant startedAt,
        Instant completedAt,
        Long durationMs,
        String errorCode,
        String errorMessage,
        List<AgentRunStepDetail> steps
) {
    public AgentRunDetail {
        steps = steps == null ? List.of() : List.copyOf(steps);
    }
}
