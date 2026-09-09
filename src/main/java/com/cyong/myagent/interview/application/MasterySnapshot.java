package com.cyong.myagent.interview.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record MasterySnapshot(
        String knowledgeId,
        String knowledgePoint,
        int attemptCount,
        BigDecimal averageScore,
        Instant lastAnsweredAt,
        List<String> errorTypes,
        String masteryLevel
) {
}
