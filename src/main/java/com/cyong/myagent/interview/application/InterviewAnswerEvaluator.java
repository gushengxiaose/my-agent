package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;

public interface InterviewAnswerEvaluator {

    InterviewEvaluation evaluate(InterviewQuestion question, String askedQuestion, String userAnswer);

    default InterviewEvaluation evaluate(InterviewQuestion question, String userAnswer) {
        return evaluate(question, question == null ? "" : question.title(), userAnswer);
    }
}
