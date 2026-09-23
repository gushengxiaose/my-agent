package com.cyong.myagent.interview.application;

import com.cyong.myagent.infrastructure.persistence.InterviewSessionEntity;

import java.math.BigDecimal;
import java.time.Instant;

public record InterviewSessionView(
        String id,
        String targetRole,
        String direction,
        String difficulty,
        String status,
        int currentTurnNo,
        int totalQuestions,
        int answeredQuestions,
        int progressPercent,
        InterviewQuestionView currentQuestion,
        BigDecimal totalScore,
        Instant startedAt,
        Instant updatedAt,
        Instant completedAt,
        String trainingMode
) {
    public static InterviewSessionView from(InterviewSessionEntity session,
                                             InterviewTurnView currentTurn,
                                             int answeredQuestions) {
        return from(session, currentTurn, answeredQuestions, 0);
    }

    public static InterviewSessionView from(InterviewSessionEntity session,
                                             InterviewTurnView currentTurn,
                                             int answeredQuestions,
                                             int followUpCount) {
        int progress = session.getTotalQuestions() == 0 ? 0
                : Math.min(100, answeredQuestions * 100 / session.getTotalQuestions());
        InterviewQuestionView question = currentTurn == null ? null : new InterviewQuestionView(
                currentTurn.knowledgeId(), currentTurn.questionTitle(), currentTurn.category(),
                currentTurn.difficulty(), currentTurn.questionText(), null, currentTurn.followUp(),
                followUpCount, InterviewFollowUpPolicy.MAX_FOLLOW_UPS_PER_QUESTION);
        return new InterviewSessionView(session.getId(), session.getTargetRole(), session.getDirection(),
                session.getDifficulty(), session.getStatus().name(), session.getCurrentTurnNo(),
                session.getTotalQuestions(), answeredQuestions, progress, question,
                session.getTotalScore(), session.getStartedAt(), session.getUpdatedAt(),
                session.getCompletedAt(), session.isDailyReview() ? "DAILY_REVIEW" : "MOCK_INTERVIEW");
    }
}
