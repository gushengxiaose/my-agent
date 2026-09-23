package com.cyong.myagent.interview.application;

import com.cyong.myagent.interview.domain.InterviewEvaluation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Sm2SchedulerTest {
    private static final Instant NOW = Instant.parse("2026-09-17T03:00:00Z");

    @Test
    void schedulesOneSixAndFifteenDaysForGoodRecall() {
        var initial = new Sm2Scheduler.State(0, 0, new BigDecimal("2.50"));
        var first = Sm2Scheduler.schedule(initial, 4, NOW);
        assertEquals(1, first.intervalDays());
        assertEquals(NOW.plusSeconds(86400), first.nextReviewAt());
        var second = Sm2Scheduler.schedule(state(first), 4, first.nextReviewAt());
        assertEquals(6, second.intervalDays());
        var third = Sm2Scheduler.schedule(state(second), 4, second.nextReviewAt());
        assertEquals(15, third.intervalDays());
        assertEquals(3, third.repetitions());
        assertEquals(new BigDecimal("2.50"), third.easeFactor());
    }

    @Test
    void updatesEaseAfterUsingPreviousEaseAndRestartsAfterFailure() {
        var result = Sm2Scheduler.schedule(new Sm2Scheduler.State(2, 6, new BigDecimal("2.50")), 5, NOW);
        assertEquals(15, result.intervalDays());
        assertEquals(new BigDecimal("2.60"), result.easeFactor());
        var failed = Sm2Scheduler.schedule(state(result), 2, result.nextReviewAt());
        assertEquals(0, failed.repetitions());
        assertEquals(1, failed.intervalDays());
        assertEquals(new BigDecimal("2.28"), failed.easeFactor());
        var retry = Sm2Scheduler.schedule(state(failed), 4, failed.nextReviewAt());
        assertEquals(1, retry.repetitions());
        assertEquals(1, retry.intervalDays());
    }

    @Test
    void enforcesEaseFloorAndRejectsInvalidQuality() {
        var state = new Sm2Scheduler.State(0, 1, new BigDecimal("1.30"));
        assertEquals(new BigDecimal("1.30"), Sm2Scheduler.schedule(state, 0, NOW).easeFactor());
        assertThrows(IllegalArgumentException.class, () -> Sm2Scheduler.schedule(state, -1, NOW));
        assertThrows(IllegalArgumentException.class, () -> Sm2Scheduler.schedule(state, 6, NOW));
    }

    @ParameterizedTest
    @CsvSource({"0,0", "39,0", "40,1", "59,1", "60,2", "69,2", "70,3", "79,3", "80,4", "89,4", "90,5", "100,5"})
    void mapsScoreBoundaries(int score, int quality) {
        assertEquals(quality, Sm2Scheduler.quality(evaluation(score, List.of())));
    }

    @Test
    void misconceptionPreventsPromotionEvenWithHighTotalScore() {
        assertEquals(2, Sm2Scheduler.quality(evaluation(95, List.of("错误地认为 HashMap 线程安全"))));
    }

    static InterviewEvaluation evaluation(int score, List<String> errors) {
        return new InterviewEvaluation(score, score, score, score, score, List.of("数组"), List.of(),
                errors, List.of(), false, "", List.of("q1"));
    }

    private Sm2Scheduler.State state(Sm2Scheduler.Schedule value) {
        return new Sm2Scheduler.State(value.repetitions(), value.intervalDays(), value.easeFactor());
    }
}
