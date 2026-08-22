package com.cyong.myagent.infrastructure.ai;

import com.cyong.myagent.domain.InterviewQuestion;
import org.junit.jupiter.api.Test;


import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnswerPromptBuilderTest {
    private final AnswerPromptBuilder answerPromptBuilder = new AnswerPromptBuilder();

    @Test
    void systemPromptShouldContainKnowledgeBoundaryRules() {
        String prompt = answerPromptBuilder.systemPrompt();

        assertTrue(prompt.contains("只能基于"));
        assertTrue(prompt.contains("本地题库上下文"));
        assertTrue(prompt.contains("不要编造"));
        assertTrue(prompt.contains("当前知识库没有足够信息"));
        assertTrue(prompt.contains("不要自行设计代码题"));
        assertTrue(prompt.contains("知识点问题"));
        assertTrue(prompt.contains("禁止输出代码块"));
    }

    @Test
    void systemPromptShouldContainRequiredAnswerSections() {
        String prompt = answerPromptBuilder.systemPrompt();

        assertTrue(prompt.contains("核心结论"));
        assertTrue(prompt.contains("原理解释"));
        assertTrue(prompt.contains("面试回答版本"));
        assertTrue(prompt.contains("常见追问"));
    }

    @Test
    void userPromptShouldContainQuestionAndContext() {
        var question = new InterviewQuestion(
                1L,
                "HashMap 的底层实现原理是什么？（JDK 1.8）",
                "Java 集合",
                "中等",
                List.of("HashMap", "集合"),
                List.of("HashMap", "数组", "链表", "红黑树"),
                "HashMap 底层采用数组、链表和红黑树。",
                "JDK 1.8 中 HashMap 使用数组 + 链表 + 红黑树。"
        );

        String prompt = answerPromptBuilder.userPrompt(
                "HashMap 的底层结构是什么？",
                List.of(question)
        );

        assertTrue(prompt.contains("HashMap 的底层结构是什么？"));
        assertTrue(prompt.contains("本地题库上下文"));
        assertTrue(prompt.contains("Knowledge ID: 1"));
        assertTrue(prompt.contains("HashMap 的底层实现原理是什么？"));
        assertTrue(prompt.contains("Java 集合"));
        assertTrue(prompt.contains("数组"));
        assertTrue(prompt.contains("红黑树"));
    }
}
