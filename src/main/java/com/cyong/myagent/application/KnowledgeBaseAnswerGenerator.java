package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class KnowledgeBaseAnswerGenerator implements AnswerGenerator {

    @Override
    public String generate(String userMessage, List<InterviewQuestion> questions) {
        InterviewQuestion first = questions.get(0);

        if (first.detailedAnswer() != null && !first.detailedAnswer().isBlank()) {
            return first.detailedAnswer();
        }

        return first.shortAnswer();
    }
}