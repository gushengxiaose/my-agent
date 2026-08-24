package com.cyong.myagent.application;

public record AgentRunMetrics(
        long totalRuns,
        long succeededRuns,
        long failedRuns,
        double successRate,
        long measuredRuns,
        long interviewRuns,
        long groundedInterviewRuns,
        double groundedInterviewRate,
        long aiGeneratedRuns,
        double aiGeneratedRate,
        long toolRuns,
        long successfulToolRuns,
        double toolSuccessRate,
        long ratedRuns,
        long positiveRatings,
        double feedbackHelpfulRate,
        long averageDurationMs
) {
}
