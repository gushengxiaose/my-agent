package com.cyong.myagent.infrastructure.ai;

import com.cyong.myagent.application.AnswerFormatValidator;
import com.cyong.myagent.application.AnswerGenerator;
import com.cyong.myagent.application.InterviewAnswerFormatter;
import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Lazy
@ConditionalOnExpression("'${spring.ai.model.chat:none}' == 'dashscope' or '${spring.ai.model.chat:none}' == 'ollama'")
public class SpringAiAnswerGenerator implements AnswerGenerator {

    @org.springframework.beans.factory.annotation.Autowired
    private com.cyong.myagent.application.ExternalCalls externalCalls;
    private <T> T modelCall(java.util.function.Supplier<T> action) {
        return externalCalls == null ? action.get() : externalCalls.model(action);
    }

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

        String content;
        try {
            content = modelCall(() -> chatClient.prompt()
                .system(answerPromptBuilder.systemPrompt())
                .user(answerPromptBuilder.userPrompt(userMessage, questions))
                .call()
                .content());
        } catch (RuntimeException exception) {
            if (Thread.currentThread().isInterrupted() || exception instanceof java.util.concurrent.CancellationException) throw exception;
            return fallbackAnswer(questions.get(0));
        }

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
        return InterviewAnswerFormatter.format(question);
    }
}
