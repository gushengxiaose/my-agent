package com.cyong.myagent.application;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AskQuestionService {
    private final QuestionSearchService questionSearchService;
    private final AnswerGenerator answerGenerator;

    public AskQuestionService(QuestionSearchService questionSearchService, AnswerGenerator answerGenerator) {
        this.questionSearchService = questionSearchService;
        this.answerGenerator = answerGenerator;
    }

    public ChatAnswer ask(String message){
        // 1. 调用搜索服务
        // 2. 没有结果时返回兜底答案
        // 3. 截取前 3 条题目
        // 4. 调用 answerGenerator 生成答案
        // 5. 组装 QuestionReference
        // 6. 返回 ChatAnswer
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message 不能为空");
        }
        var questions = questionSearchService.search(message);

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
