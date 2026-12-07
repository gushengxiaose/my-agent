package com.cyong.myagent.interview.application;

import com.cyong.myagent.interview.domain.InterviewEvaluation;

/**
 * Keeps a weak answer actionable without allowing one topic to consume an
 * unbounded interview session.
 */
public final class InterviewFollowUpPolicy {

    public static final int MAX_FOLLOW_UPS_PER_QUESTION = 2;

    private InterviewFollowUpPolicy() {
    }

    public static boolean shouldSwitchTopic(InterviewEvaluation evaluation) {
        return evaluation != null && evaluation.updatesLearningState()
                && (evaluation.totalScore() < 75
                || !evaluation.missingKnowledgePoints().isEmpty()
                || !evaluation.misconceptions().isEmpty());
    }

    public static boolean shouldAskFollowUp(InterviewEvaluation evaluation, int previousFollowUps) {
        return evaluation != null
                && evaluation.needsFollowUp()
                && previousFollowUps < MAX_FOLLOW_UPS_PER_QUESTION;
    }

    public static String endReason(InterviewEvaluation evaluation, int previousFollowUps) {
        if (previousFollowUps >= MAX_FOLLOW_UPS_PER_QUESTION && evaluation != null
                && evaluation.needsFollowUp()) {
            return "本题已完成最多 " + MAX_FOLLOW_UPS_PER_QUESTION
                    + " 次追问，系统将保留当前反馈并进入下一题。";
        }
        return "本题的关键要求已经覆盖，可以进入下一题。";
    }
}
