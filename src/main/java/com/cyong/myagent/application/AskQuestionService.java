package com.cyong.myagent.application;

import com.cyong.myagent.domain.QuestionReference;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AskQuestionService {

    private static final Pattern QUESTION_GENERATION_PATTERN = Pattern.compile(
            ".*(给出|给我|出|来|考我|随机).{0,5}(一道|一题|个题|题目|面试题).*"
    );

    private final RagKnowledgeService ragKnowledgeService;
    private final AnswerGenerator answerGenerator;

    public AskQuestionService(RagKnowledgeService ragKnowledgeService,
                              @Lazy AnswerGenerator answerGenerator) {
        this.ragKnowledgeService = ragKnowledgeService;
        this.answerGenerator = answerGenerator;
    }

    public ChatAnswer ask(String message) {
        InputLimits.text(message, "message", 2000);
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message 不能为空");
        }

        boolean questionGenerationRequest = isQuestionGenerationRequest(message);
        var questions = questionGenerationRequest
                ? ragKnowledgeService.selectQuestionsForGeneration(message)
                : ragKnowledgeService.retrieveQuestion(message);

        if (questions.isEmpty()) {
            return new ChatAnswer("抱歉，我没有找到相关的面试题目。", List.of());
        }

        var topQuestions = questions.stream()
                .limit(3)
                .toList();

        if (questionGenerationRequest) {
            var question = topQuestions.get(0);
            return new ChatAnswer(
                    "面试题：\n" + question.title() + "\n\n请你先作答，我会根据你的回答继续追问和点评。",
                    List.of(QuestionReference.from(question))
            );
        }

        var answer = answerGenerator.generate(message, topQuestions);
        var references = topQuestions.stream()
                .map(QuestionReference::from)
                .toList();

        return new ChatAnswer(answer, references);
    }

    private boolean isQuestionGenerationRequest(String message) {
        String normalized = message
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", "");

        if (normalized.contains("答案")
                || normalized.contains("题解")
                || normalized.contains("解析")) {
            return false;
        }

        return QUESTION_GENERATION_PATTERN.matcher(normalized).matches();
    }
}
