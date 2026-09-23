package com.cyong.myagent.interview.application;

import com.cyong.myagent.interview.domain.InterviewEvaluation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/** Pure SM-2 scheduling logic. A score is mapped to the standard 0..5 quality scale. */
public final class Sm2Scheduler {

    public static final BigDecimal DEFAULT_EASE_FACTOR = BigDecimal.valueOf(2.50);
    public static final int PASSING_QUALITY = 3;
    private static final BigDecimal MIN_EASE_FACTOR = BigDecimal.valueOf(1.30);

    private Sm2Scheduler() {
    }

    public static Schedule schedule(State state, int quality, Instant reviewedAt) {
        if (state == null || reviewedAt == null) {
            throw new IllegalArgumentException("复习状态和复习时间不能为空");
        }
        if (quality < 0 || quality > 5) {
            throw new IllegalArgumentException("SM-2 quality 必须在 0 到 5 之间");
        }
        int normalizedQuality = quality;
        BigDecimal ease = state.easeFactor()
                .max(MIN_EASE_FACTOR)
                .setScale(2, RoundingMode.HALF_UP);
        int repetitions;
        int intervalDays;
        if (normalizedQuality < PASSING_QUALITY) {
            repetitions = 0;
            intervalDays = 1;
        } else if (state.repetitions() == 0) {
            repetitions = 1;
            intervalDays = 1;
        } else if (state.repetitions() == 1) {
            repetitions = 2;
            intervalDays = 6;
        } else {
            repetitions = Math.addExact(state.repetitions(), 1);
            intervalDays = Math.toIntExact(Math.max(1, Math.round(state.intervalDays() * ease.doubleValue())));
        }

        BigDecimal nextEase = ease.add(BigDecimal.valueOf(
                        0.1 - (5 - normalizedQuality) * (0.08 + (5 - normalizedQuality) * 0.02)))
                .max(MIN_EASE_FACTOR)
                .setScale(2, RoundingMode.HALF_UP);
        return new Schedule(repetitions, intervalDays, nextEase,
                reviewedAt.plusSeconds(intervalDays * 86_400L), reviewedAt, normalizedQuality);
    }

    public static int quality(InterviewEvaluation evaluation) {
        if (evaluation == null) throw new IllegalArgumentException("评价不能为空");
        int score = evaluation.totalScore();
        int quality = score >= 90 ? 5
                : score >= 80 ? 4
                : score >= 70 ? 3
                : score >= 60 ? 2
                : score >= 40 ? 1 : 0;
        // A fluent answer with an explicit misconception must not advance review intervals.
        return evaluation.misconceptions().isEmpty() ? quality : Math.min(2, quality);
    }

    public record State(int repetitions, int intervalDays, BigDecimal easeFactor) {
        public State {
            if (repetitions < 0 || intervalDays < 0 || easeFactor == null) {
                throw new IllegalArgumentException("SM-2 状态无效");
            }
        }
    }

    public record Schedule(int repetitions, int intervalDays, BigDecimal easeFactor,
                           Instant nextReviewAt, Instant reviewedAt, int quality) {
    }
}
