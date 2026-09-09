package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;

public record InterviewQuestionView(
        String knowledgeId,
        String title,
        String category,
        String difficulty,
        String questionText,
        String sourceFile,
        boolean followUp,
        int followUpCount,
        int maxFollowUps
) {
    public InterviewQuestionView(String knowledgeId, String title, String category,
                                 String difficulty, String questionText,
                                 String sourceFile, boolean followUp) {
        this(knowledgeId, title, category, difficulty, questionText, sourceFile,
                followUp, followUp ? 1 : 0, InterviewFollowUpPolicy.MAX_FOLLOW_UPS_PER_QUESTION);
    }

    public static InterviewQuestionView from(InterviewQuestion question, String questionText,
                                             boolean followUp) {
        return new InterviewQuestionView(question.id(), question.title(), question.category(),
                question.difficult(), questionText, question.sourceFile(), followUp);
    }

    public static InterviewQuestionView from(InterviewQuestion question, String questionText,
                                             boolean followUp, int followUpCount) {
        return new InterviewQuestionView(question.id(), question.title(), question.category(),
                question.difficult(), questionText, question.sourceFile(), followUp,
                followUpCount, InterviewFollowUpPolicy.MAX_FOLLOW_UPS_PER_QUESTION);
    }
}
