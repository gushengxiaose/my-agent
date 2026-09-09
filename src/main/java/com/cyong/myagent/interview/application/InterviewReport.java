package com.cyong.myagent.interview.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record InterviewReport(
        String id,
        String sessionId,
        BigDecimal totalScore,
        Map<String, Double> domainScores,
        List<String> weakKnowledgePoints,
        List<String> commonErrors,
        List<String> reviewOrder,
        String nextTrainingAdvice,
        List<InterviewTurnView> turns,
        Instant createdAt
) {
}
