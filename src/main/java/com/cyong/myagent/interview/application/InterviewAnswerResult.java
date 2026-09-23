package com.cyong.myagent.interview.application;

import com.cyong.myagent.interview.domain.InterviewEvaluation;

public record InterviewAnswerResult(
        InterviewSessionView session,
        InterviewTurnView turn,
        InterviewEvaluation evaluation,
        boolean completed,
        boolean canContinue,
        String runId,
        QuestionReviewSnapshot review
) {
}
