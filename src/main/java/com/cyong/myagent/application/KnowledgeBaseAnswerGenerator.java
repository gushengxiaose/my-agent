package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "none", matchIfMissing = true)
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
