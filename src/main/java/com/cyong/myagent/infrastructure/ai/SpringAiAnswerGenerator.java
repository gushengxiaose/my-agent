package com.cyong.myagent.infrastructure.ai;

import com.cyong.myagent.application.AnswerFormatValidator;
import com.cyong.myagent.application.AnswerGenerator;
import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Lazy
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "dashscope")
public class SpringAiAnswerGenerator implements AnswerGenerator {

    private final ChatClient chatClient;
    private final AnswerPromptBuilder answerPromptBuilder;
    private final AnswerFormatValidator answerFormatValidator;

    public SpringAiAnswerGenerator(ChatClient.Builder chatClientBuilder,
                                   AnswerPromptBuilder answerPromptBuilder,
                                   AnswerFormatValidator answerFormatValidator) {
        this.chatClient = chatClientBuilder.build();
        this.answerPromptBuilder = answerPromptBuilder;
        this.answerFormatValidator = answerFormatValidator;
    }

    @Override
    public String generate(String userMessage, List<InterviewQuestion> questions) {
        if (questions == null || questions.isEmpty()) {
            throw new IllegalArgumentException("questions must not be empty");
        }

        String content = chatClient.prompt()
                .system(answerPromptBuilder.systemPrompt())
                .user(answerPromptBuilder.userPrompt(userMessage, questions))
                .call()
                .content();

        if (content == null || content.isBlank()) {
            return fallbackAnswer(questions.get(0));
        }
        String answer = content.trim();

        if(!answerFormatValidator.isValid(answer)) {
            return fallbackAnswer(questions.get(0));
        }

        return content.trim();
    }

    private String fallbackAnswer(InterviewQuestion question) {
        if (question.detailedAnswer() != null && !question.detailedAnswer().isBlank()) {
            return question.detailedAnswer();
        }

        return question.shortAnswer();
    }
}
