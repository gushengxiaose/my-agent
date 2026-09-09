package com.cyong.myagent.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "interview_reports")
public class InterviewReportEntity {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "session_id", nullable = false, length = 36)
    private String sessionId;

    @Column(name = "total_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal totalScore;

    @Column(name = "domain_scores_json", nullable = false, columnDefinition = "LONGTEXT")
    private String domainScoresJson;

    @Column(name = "weak_knowledge_points_json", nullable = false, columnDefinition = "LONGTEXT")
    private String weakKnowledgePointsJson;

    @Column(name = "common_errors_json", nullable = false, columnDefinition = "LONGTEXT")
    private String commonErrorsJson;

    @Column(name = "review_order_json", nullable = false, columnDefinition = "LONGTEXT")
    private String reviewOrderJson;

    @Column(name = "next_training_advice", nullable = false, columnDefinition = "LONGTEXT")
    private String nextTrainingAdvice;

    @Column(name = "turns_json", nullable = false, columnDefinition = "LONGTEXT")
    private String turnsJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InterviewReportEntity() {
    }

    public InterviewReportEntity(String id, String sessionId, BigDecimal totalScore,
                                 String domainScoresJson, String weakKnowledgePointsJson,
                                 String commonErrorsJson, String reviewOrderJson,
                                 String nextTrainingAdvice, String turnsJson, Instant createdAt) {
        this.id = id;
        this.sessionId = sessionId;
        this.totalScore = totalScore;
        this.domainScoresJson = domainScoresJson;
        this.weakKnowledgePointsJson = weakKnowledgePointsJson;
        this.commonErrorsJson = commonErrorsJson;
        this.reviewOrderJson = reviewOrderJson;
        this.nextTrainingAdvice = nextTrainingAdvice;
        this.turnsJson = turnsJson;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getSessionId() { return sessionId; }
    public BigDecimal getTotalScore() { return totalScore; }
    public String getDomainScoresJson() { return domainScoresJson; }
    public String getWeakKnowledgePointsJson() { return weakKnowledgePointsJson; }
    public String getCommonErrorsJson() { return commonErrorsJson; }
    public String getReviewOrderJson() { return reviewOrderJson; }
    public String getNextTrainingAdvice() { return nextTrainingAdvice; }
    public String getTurnsJson() { return turnsJson; }
    public Instant getCreatedAt() { return createdAt; }
}
