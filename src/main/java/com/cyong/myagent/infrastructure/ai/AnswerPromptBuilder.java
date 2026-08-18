package com.cyong.myagent.infrastructure.ai;

import com.cyong.myagent.domain.InterviewQuestion;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AnswerPromptBuilder {

    public String systemPrompt(){
        return """
                你是 my-agent 的 Java 面试辅导助手。

                你必须遵守以下规则：
                1. 只能基于用户提供的“本地题库上下文”回答。
                2. 如果上下文中没有足够信息回答问题，直接回答：“当前知识库没有足够信息回答这个问题。”
                3. 不要编造题库中不存在的知识点、题号、引用或案例。
                4. 不要扩展到和上下文无关的主题。
                5. 回答必须使用中文，风格要适合 Java 面试复述。

                回答固定使用以下结构：
                1. 核心结论
                2. 原理解释
                3. 面试回答版本
                4. 常见追问
                """;
    }

    public String userPrompt(String userMessage, List<InterviewQuestion> questions){
        return """
                用户问题：
                %s

                本地题库上下文：
                ----------------
                %s
                ----------------

                请严格根据上面的本地题库上下文回答用户问题。
                """.formatted(userMessage, buildContext(questions));
    }
    public String buildContext(List<InterviewQuestion> questions) {
        StringBuilder context = new StringBuilder();

        for (InterviewQuestion question : questions) {
            context.append("Question ID: ")
                    .append(question.id())
                    .append('\n');
            context.append("Title: ")
                    .append(question.title())
                    .append('\n');
            context.append("Category: ")
                    .append(question.category())
                    .append('\n');
            context.append("Tags: ")
                    .append(String.join(", ", question.tags()))
                    .append('\n');
            context.append("Short answer: ")
                    .append(question.shortAnswer())
                    .append('\n');
            context.append("Detailed answer: ")
                    .append(question.detailedAnswer())
                    .append("\n\n");
        }

        return context.toString().trim();
    }
}
