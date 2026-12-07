package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewSessionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "interview_sessions")
public class InterviewSessionEntity {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "target_role", nullable = false, length = 120)
    private String targetRole;

    @Column(nullable = false, length = 120)
    private String direction;

    @Column(nullable = false, length = 32)
    private String difficulty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private InterviewSessionStatus status;

    @Column(name = "current_question_id", length = 120)
    private String currentQuestionId;

    @Column(name = "current_question_title", length = 500)
    private String currentQuestionTitle;

    @Column(name = "current_turn_no", nullable = false)
    private int currentTurnNo;

    @Column(name = "total_questions", nullable = false)
    private int totalQuestions;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "total_score", precision = 5, scale = 2)
    private BigDecimal totalScore;

    @Column(name = "review_question_ids_json", columnDefinition = "LONGTEXT")
    private String reviewQuestionIdsJson;

    @Column(name = "resume_context", columnDefinition = "LONGTEXT")
    private String resumeContext;

    public void setResumeContext(String resumeContext) { this.resumeContext = resumeContext; }
    public String getResumeContext() { return resumeContext; }

    @Version
    private Long version;

    @Column(name = "evaluation_token", length = 36)
    private String evaluationToken;
    public String getEvaluationToken() { return evaluationToken; }
    public void claimEvaluation(String token, Instant now) { evaluationToken = token; evaluating(now); }


    public void setReviewQuestionIdsJson(String reviewQuestionIdsJson) {
        this.reviewQuestionIdsJson = reviewQuestionIdsJson;
    }

    public String getReviewQuestionIdsJson() { return reviewQuestionIdsJson; }
    public boolean isDailyReview() { return reviewQuestionIdsJson != null; }

    protected InterviewSessionEntity() {
    }

    public InterviewSessionEntity(String id, String targetRole, String direction,
                                  String difficulty, int totalQuestions, Instant startedAt) {
        this.id = id;
        this.targetRole = targetRole;
        this.direction = direction;
        this.difficulty = difficulty;
        this.totalQuestions = totalQuestions;
        this.status = InterviewSessionStatus.CREATED;
        this.currentTurnNo = 0;
        this.startedAt = startedAt;
        this.updatedAt = startedAt;
    }

    public void selectQuestion(InterviewQuestion question, int turnNo, Instant updatedAt) {
        this.currentQuestionId = question.id();
        this.currentQuestionTitle = question.title();
        this.currentTurnNo = turnNo;
        this.evaluationToken = null;
        this.status = InterviewSessionStatus.WAITING_FOR_ANSWER;
        this.updatedAt = updatedAt;
    }

    public void selectFollowUp(String questionText, int turnNo, Instant updatedAt) {
        this.currentQuestionId = this.currentQuestionId;
        this.currentQuestionTitle = questionText;
        this.currentTurnNo = turnNo;
        this.evaluationToken = null;
        this.status = InterviewSessionStatus.WAITING_FOR_ANSWER;
        this.updatedAt = updatedAt;
    }

    public void evaluating(Instant updatedAt) {
        this.status = InterviewSessionStatus.EVALUATING;
        this.updatedAt = updatedAt;
    }

    public void followUp(Instant updatedAt) {
        this.evaluationToken = null;
        this.status = InterviewSessionStatus.FOLLOW_UP;
        this.updatedAt = updatedAt;
    }

    public void waitingForNext(Instant updatedAt) {
        this.evaluationToken = null;
        this.status = InterviewSessionStatus.WAITING_FOR_ANSWER;
        this.updatedAt = updatedAt;
    }

    public void complete(BigDecimal totalScore, Instant completedAt) {
        this.evaluationToken = null;
        this.status = InterviewSessionStatus.COMPLETED;
        this.totalScore = totalScore;
        this.completedAt = completedAt;
        this.updatedAt = completedAt;
    }

    public String getId() { return id; }
    public String getTargetRole() { return targetRole; }
    public String getDirection() { return direction; }
    public String getDifficulty() { return difficulty; }
    public InterviewSessionStatus getStatus() { return status; }
    public String getCurrentQuestionId() { return currentQuestionId; }
    public String getCurrentQuestionTitle() { return currentQuestionTitle; }
    public int getCurrentTurnNo() { return currentTurnNo; }
    public int getTotalQuestions() { return totalQuestions; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public BigDecimal getTotalScore() { return totalScore; }
}
