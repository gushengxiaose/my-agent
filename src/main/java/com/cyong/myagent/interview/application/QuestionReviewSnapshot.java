package com.cyong.myagent.interview.application;

import java.math.BigDecimal;
import java.time.Instant;

public record QuestionReviewSnapshot(
        String questionId,
        int repetitions,
        int intervalDays,
        BigDecimal easeFactor,
        Instant nextReviewAt,
        Instant lastReviewedAt,
        Integer lastQuality,
        int lapseCount
) {
    public boolean dueAt(Instant now) {
        return !nextReviewAt.isAfter(now);
    }
}
