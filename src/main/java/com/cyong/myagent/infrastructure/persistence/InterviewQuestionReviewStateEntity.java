package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.interview.application.Sm2Scheduler;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "interview_question_review_states")
public class InterviewQuestionReviewStateEntity {

    @Id
    @Column(name = "question_id", length = 120, nullable = false)
    private String questionId;

    @Column(nullable = false)
    private int repetitions;

    @Column(name = "interval_days", nullable = false)
    private int intervalDays;

    @Column(name = "ease_factor", nullable = false, precision = 4, scale = 2)
    private BigDecimal easeFactor;

    @Column(name = "next_review_at", nullable = false)
    private Instant nextReviewAt;

    @Column(name = "last_reviewed_at", nullable = false)
    private Instant lastReviewedAt;

    @Column(name = "last_quality")
    private Integer lastQuality;

    @Version
    private Long version;

    @Column(name = "lapse_count", nullable = false)
    private int lapseCount;

    protected InterviewQuestionReviewStateEntity() {
    }

    public InterviewQuestionReviewStateEntity(String questionId) {
        this.questionId = questionId;
        this.repetitions = 0;
        this.intervalDays = 0;
        this.easeFactor = Sm2Scheduler.DEFAULT_EASE_FACTOR;
        this.lapseCount = 0;
    }

    public void apply(Sm2Scheduler.Schedule schedule) {
        this.repetitions = schedule.repetitions();
        this.intervalDays = schedule.intervalDays();
        this.easeFactor = schedule.easeFactor();
        this.nextReviewAt = schedule.nextReviewAt();
        this.lastReviewedAt = schedule.reviewedAt();
        this.lastQuality = schedule.quality();
        if (schedule.quality() < Sm2Scheduler.PASSING_QUALITY) {
            this.lapseCount++;
        }
    }

    public String getQuestionId() { return questionId; }
    public int getRepetitions() { return repetitions; }
    public int getIntervalDays() { return intervalDays; }
    public BigDecimal getEaseFactor() { return easeFactor; }
    public Instant getNextReviewAt() { return nextReviewAt; }
    public Instant getLastReviewedAt() { return lastReviewedAt; }
    public Integer getLastQuality() { return lastQuality; }
    public int getLapseCount() { return lapseCount; }
}
