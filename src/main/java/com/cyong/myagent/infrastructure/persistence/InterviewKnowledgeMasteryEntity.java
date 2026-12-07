package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.interview.domain.InterviewEvaluation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "interview_knowledge_mastery", uniqueConstraints =
        @jakarta.persistence.UniqueConstraint(columnNames = {"knowledge_id", "knowledge_point"}))
public class InterviewKnowledgeMasteryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "knowledge_id", nullable = false, length = 120)
    private String knowledgeId;

    @Column(name = "knowledge_point", nullable = false, length = 200)
    private String knowledgePoint;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "average_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal averageScore;

    @Column(name = "last_answered_at", nullable = false)
    private Instant lastAnsweredAt;

    @Column(name = "error_types_json", columnDefinition = "LONGTEXT")
    private String errorTypesJson;

    @Column(name = "mastery_level", nullable = false, length = 32)
    private String masteryLevel;

    @jakarta.persistence.Version
    private Long version;

    protected InterviewKnowledgeMasteryEntity() {
    }

    public InterviewKnowledgeMasteryEntity(String knowledgeId, String knowledgePoint,
                                           ObjectMapper objectMapper, InterviewEvaluation evaluation,
                                           Instant answeredAt) {
        this(knowledgeId, knowledgePoint, objectMapper, evaluation, answeredAt, evaluation.totalScore());
    }

    public InterviewKnowledgeMasteryEntity(String knowledgeId, String knowledgePoint,
                                           ObjectMapper objectMapper, InterviewEvaluation evaluation,
                                           Instant answeredAt, int pointScore) {
        this.knowledgeId = knowledgeId;
        this.knowledgePoint = knowledgePoint;
        this.attemptCount = 0;
        this.averageScore = BigDecimal.ZERO;
        this.masteryLevel = "WEAK";
        record(evaluation, objectMapper, answeredAt, pointScore);
    }

    public void record(InterviewEvaluation evaluation, ObjectMapper objectMapper, Instant answeredAt) {
        record(evaluation, objectMapper, answeredAt, evaluation.totalScore());
    }

    public void record(InterviewEvaluation evaluation, ObjectMapper objectMapper, Instant answeredAt, int pointScore) {
        BigDecimal oldTotal = averageScore.multiply(BigDecimal.valueOf(attemptCount));
        attemptCount++;
        averageScore = oldTotal.add(BigDecimal.valueOf(pointScore))
                .divide(BigDecimal.valueOf(attemptCount), 2, RoundingMode.HALF_UP);
        lastAnsweredAt = answeredAt;
        this.masteryLevel = averageScore.compareTo(BigDecimal.valueOf(80)) >= 0
                ? "MASTERED"
                : averageScore.compareTo(BigDecimal.valueOf(60)) >= 0 ? "DEVELOPING" : "WEAK";
        Set<String> errors = new LinkedHashSet<>(readErrors(objectMapper));
        if (!evaluation.missingKnowledgePoints().isEmpty()) {
            errors.add("MISSING_KNOWLEDGE");
        }
        if (!evaluation.misconceptions().isEmpty()) {
            errors.add("MISCONCEPTION");
        }
        if (evaluation.principleDepth() < 60) {
            errors.add("SHALLOW_PRINCIPLE");
        }
        try {
            errorTypesJson = objectMapper.writeValueAsString(new ArrayList<>(errors));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("掌握度错误类型序列化失败", exception);
        }
    }

    private List<String> readErrors(ObjectMapper objectMapper) {
        if (errorTypesJson == null || errorTypesJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(errorTypesJson,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
        } catch (Exception ignored) {
            return List.of();
        }
    }

    public String getKnowledgeId() { return knowledgeId; }
    public String getKnowledgePoint() { return knowledgePoint; }
    public int getAttemptCount() { return attemptCount; }
    public BigDecimal getAverageScore() { return averageScore; }
    public Instant getLastAnsweredAt() { return lastAnsweredAt; }
    public String getErrorTypesJson() { return errorTypesJson; }
    public String getMasteryLevel() { return masteryLevel; }
}
