package com.cyong.myagent.application;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AskQuestionService {

    private final RagKnowledgeService ragKnowledgeService;
    private final AnswerGenerator answerGenerator;

    public AskQuestionService(RagKnowledgeService ragKnowledgeService, AnswerGenerator answerGenerator) {
        this.ragKnowledgeService = ragKnowledgeService;
        this.answerGenerator = answerGenerator;
    }

    public ChatAnswer ask(String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message 不能为空");
        }

        var questions = ragKnowledgeService.retrieveQuestion(message);

        if (questions.isEmpty()) {
            return new ChatAnswer("抱歉，我没有找到相关的面试题目。", List.of());
        }

        var topQuestions = questions.stream()
                .limit(3)
                .toList();

        var answer = answerGenerator.generate(message, topQuestions);
        var references = topQuestions.stream()
                .map(q -> new QuestionReference(q.id(), q.title()))
                .toList();

        return new ChatAnswer(answer, references);
    }
}
