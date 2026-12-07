package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "none", matchIfMissing = true)
public class DeterministicInterviewAnswerEvaluator implements InterviewAnswerEvaluator {

    @Override
    public InterviewEvaluation evaluate(InterviewQuestion question, String askedQuestion, String userAnswer) {
        if (question == null) {
            throw new IllegalArgumentException("question 不能为空");
        }
        return InterviewEvaluationSupport.deterministic(question, askedQuestion, userAnswer)
                .withSource(com.cyong.myagent.interview.domain.EvaluationSource.RULE_BASED, "");
    }
}
