package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.application.AgentRunDetail;
import com.cyong.myagent.application.AgentRunStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "agent_runs")
public class AgentRunEntity {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "conversation_id", length = 36)
    private String conversationId;

    @Column(nullable = false, length = 32)
    private String mode;

    @Column(name = "user_message", nullable = false, columnDefinition = "LONGTEXT")
    private String userMessage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AgentRunStatus status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "error_message", columnDefinition = "LONGTEXT")
    private String errorMessage;

    @Column(name = "grounded_answer")
    private Boolean groundedAnswer;

    @Column(name = "ai_generated")
    private Boolean aiGenerated;

    @Column(name = "feedback_score")
    private Integer feedbackScore;

    @Column(name = "feedback_at")
    private Instant feedbackAt;

    protected AgentRunEntity() {
    }

    public static AgentRunEntity running(String id,
                                          String conversationId,
                                          String mode,
                                          String userMessage,
                                          Instant startedAt) {
        AgentRunEntity entity = new AgentRunEntity();
        entity.id = id;
        entity.conversationId = conversationId;
        entity.mode = mode;
        entity.userMessage = userMessage;
        entity.status = AgentRunStatus.RUNNING;
        entity.startedAt = startedAt;
        return entity;
    }

    public void finish(AgentRunStatus status,
                       Instant completedAt,
                       long durationMs,
                       String errorCode,
                       String errorMessage) {
        this.status = status;
        this.completedAt = completedAt;
        this.durationMs = durationMs;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    public void recordQualitySignals(boolean groundedAnswer, boolean aiGenerated) {
        this.groundedAnswer = groundedAnswer;
        this.aiGenerated = aiGenerated;
    }

    public void recordFeedback(boolean helpful, Instant feedbackAt) {
        this.feedbackScore = helpful ? 1 : 0;
        this.feedbackAt = feedbackAt;
    }

    public String getConversationId() {
        return conversationId;
    }

    public String getMode() {
        return mode;
    }

    public AgentRunStatus getStatus() {
        return status;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public Boolean getGroundedAnswer() {
        return groundedAnswer;
    }

    public Boolean getAiGenerated() {
        return aiGenerated;
    }

    public Integer getFeedbackScore() {
        return feedbackScore;
    }

    public AgentRunDetail toDetail(List<com.cyong.myagent.application.AgentRunStepDetail> steps) {
        return new AgentRunDetail(
                id,
                conversationId,
                mode,
                userMessage,
                status,
                startedAt,
                completedAt,
                durationMs,
                errorCode,
                errorMessage,
                steps
        );
    }
}
