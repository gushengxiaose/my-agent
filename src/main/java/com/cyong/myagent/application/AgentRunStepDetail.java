package com.cyong.myagent.application;

import java.time.Instant;

public record AgentRunStepDetail(
        Long id,
        int sequence,
        String type,
        String name,
        AgentStepStatus status,
        Instant startedAt,
        Instant completedAt,
        Long durationMs,
        String outputSummary,
        String errorMessage
) {
}
