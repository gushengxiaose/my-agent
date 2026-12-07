package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import com.cyong.myagent.interview.domain.InterviewTurnStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "interview_turns")
public class InterviewTurnEntity {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "session_id", nullable = false, length = 36)
    private String sessionId;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Column(name = "knowledge_id", nullable = false, length = 120)
    private String knowledgeId;

    @Column(name = "question_title", nullable = false, length = 500)
    private String questionTitle;

    @Column(name = "question_text", nullable = false, columnDefinition = "LONGTEXT")
    private String questionText;

    @Column(name = "scenario_question_json", columnDefinition = "LONGTEXT")
    private String scenarioQuestionJson;

    public void setScenarioQuestionJson(String scenarioQuestionJson) { this.scenarioQuestionJson = scenarioQuestionJson; }
    public String getScenarioQuestionJson() { return scenarioQuestionJson; }

    @Column(nullable = false, length = 120)
    private String category;

    @Column(nullable = false, length = 32)
    private String difficulty;

    @Column(name = "follow_up", nullable = false)
    private boolean followUp;

    @Column(name = "user_answer", columnDefinition = "LONGTEXT")
    private String userAnswer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private InterviewTurnStatus status;

    @Column(name = "total_score")
    private Integer totalScore;

    @Column(name = "correctness_score")
    private Integer correctnessScore;

    @Column(name = "completeness_score")
    private Integer completenessScore;

    @Column(name = "principle_depth_score")
    private Integer principleDepthScore;

    @Column(name = "expression_score")
    private Integer expressionScore;

    @Column(name = "covered_knowledge_json", columnDefinition = "LONGTEXT")
    private String coveredKnowledgeJson;

    @Column(name = "missing_knowledge_json", columnDefinition = "LONGTEXT")
    private String missingKnowledgeJson;

    @Column(name = "misconceptions_json", columnDefinition = "LONGTEXT")
    private String misconceptionsJson;

    @Column(name = "suggestions_json", columnDefinition = "LONGTEXT")
    private String suggestionsJson;

    @Column(name = "score_reason", columnDefinition = "LONGTEXT")
    private String scoreReason;

    @Column(name = "shortcomings_json", columnDefinition = "LONGTEXT")
    private String shortcomingsJson;

    @Column(name = "recommended_answer", columnDefinition = "LONGTEXT")
    private String recommendedAnswer;

    @Column(name = "needs_follow_up")
    private Boolean needsFollowUp;

    @Column(name = "follow_up_question", columnDefinition = "LONGTEXT")
    private String followUpQuestion;

    @Column(name = "reference_ids_json", columnDefinition = "LONGTEXT")
    private String referenceIdsJson;

    @Column(name = "asked_at", nullable = false)
    private Instant askedAt;

    @Column(name = "answered_at")
    private Instant answeredAt;

    @Column(name = "evaluated_at")
    private Instant evaluatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_source", length = 24)
    private com.cyong.myagent.interview.domain.EvaluationSource evaluationSource;

    @Column(name = "fallback_reason", length = 64)
    private String fallbackReason;

    public com.cyong.myagent.interview.domain.EvaluationSource getEvaluationSource() { return evaluationSource; }
    public String getFallbackReason() { return fallbackReason; }
    public void awaitRetry() { this.status = InterviewTurnStatus.ASKED; }

    protected InterviewTurnEntity() {
    }

    public InterviewTurnEntity(String sessionId, int sequenceNo, InterviewQuestion question,
                               String questionText, boolean followUp, Instant askedAt) {
        this.id = UUID.randomUUID().toString();
        this.sessionId = sessionId;
        this.sequenceNo = sequenceNo;
        this.knowledgeId = question.id();
        this.questionTitle = question.title();
        this.questionText = questionText;
        this.category = question.category();
        this.difficulty = question.difficult();
        this.followUp = followUp;
        this.status = InterviewTurnStatus.ASKED;
        this.askedAt = askedAt;
    }

    public void recordAnswer(String userAnswer, InterviewEvaluation evaluation,
                             ObjectMapper objectMapper, Instant answeredAt) {
        this.evaluationSource = evaluation.source();
        this.fallbackReason = evaluation.fallbackReason();
        this.userAnswer = userAnswer;
        this.status = InterviewTurnStatus.EVALUATED;
        this.totalScore = evaluation.totalScore();
        this.correctnessScore = evaluation.correctness();
        this.completenessScore = evaluation.completeness();
        this.principleDepthScore = evaluation.principleDepth();
        this.expressionScore = evaluation.expression();
        this.coveredKnowledgeJson = write(objectMapper, evaluation.coveredKnowledgePoints());
        this.missingKnowledgeJson = write(objectMapper, evaluation.missingKnowledgePoints());
        this.misconceptionsJson = write(objectMapper, evaluation.misconceptions());
        this.suggestionsJson = write(objectMapper, evaluation.suggestions());
        this.scoreReason = evaluation.scoreReason();
        this.shortcomingsJson = write(objectMapper, evaluation.shortcomings());
        this.recommendedAnswer = evaluation.recommendedAnswer();
        this.needsFollowUp = evaluation.needsFollowUp();
        this.followUpQuestion = evaluation.recommendedFollowUpQuestion();
        this.referenceIdsJson = write(objectMapper, evaluation.references());
        this.answeredAt = answeredAt;
        this.evaluatedAt = answeredAt;
    }

    private String write(ObjectMapper mapper, List<String> values) {
        try {
            return mapper.writeValueAsString(values);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("面试评价列表序列化失败", exception);
        }
    }

    public String getId() { return id; }
    public String getSessionId() { return sessionId; }
    public int getSequenceNo() { return sequenceNo; }
    public String getKnowledgeId() { return knowledgeId; }
    public String getQuestionTitle() { return questionTitle; }
    public String getQuestionText() { return questionText; }
    public String getCategory() { return category; }
    public String getDifficulty() { return difficulty; }
    public boolean isFollowUp() { return followUp; }
    public String getUserAnswer() { return userAnswer; }
    public InterviewTurnStatus getStatus() { return status; }
    public Integer getTotalScore() { return totalScore; }
    public Integer getCorrectnessScore() { return correctnessScore; }
    public Integer getCompletenessScore() { return completenessScore; }
    public Integer getPrincipleDepthScore() { return principleDepthScore; }
    public Integer getExpressionScore() { return expressionScore; }
    public String getCoveredKnowledgeJson() { return coveredKnowledgeJson; }
    public String getMissingKnowledgeJson() { return missingKnowledgeJson; }
    public String getMisconceptionsJson() { return misconceptionsJson; }
    public String getSuggestionsJson() { return suggestionsJson; }
    public String getScoreReason() { return scoreReason; }
    public String getShortcomingsJson() { return shortcomingsJson; }
    public String getRecommendedAnswer() { return recommendedAnswer; }
    public Boolean getNeedsFollowUp() { return needsFollowUp; }
    public String getFollowUpQuestion() { return followUpQuestion; }
    public String getReferenceIdsJson() { return referenceIdsJson; }
    public Instant getAskedAt() { return askedAt; }
    public Instant getAnsweredAt() { return answeredAt; }
    public Instant getEvaluatedAt() { return evaluatedAt; }
}
