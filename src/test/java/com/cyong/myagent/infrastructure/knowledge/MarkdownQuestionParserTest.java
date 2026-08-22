package com.cyong.myagent.infrastructure.knowledge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MarkdownQuestionParserTest {

    @Test
    void shouldBuildStableKnowledgeIdFromSourceFileAndDisplayOrder() {
        var questions = MarkdownQuestionParser.parse("java-basic.md", """
                ## 7. final、finally、finalize 有什么区别？

                分类：Java 基础
                难度：简单
                标签：final, finally
                关键词：关键字

                ### 简短回答
                三者作用不同。

                ### 详细回答
                需要分别说明。
                """);

        assertEquals(1, questions.size());
        assertEquals("java-basic-7", questions.get(0).id());
        assertEquals(7, questions.get(0).displayOrder());
        assertEquals("java-basic", questions.get(0).sourceFile());
    }

    @Test
    void shouldNormalizeSourceFileName() {
        var questions = MarkdownQuestionParser.parse("Spring Boot.md", """
                ## 1. 什么是 Spring Boot？

                分类：Spring Boot
                难度：简单
                标签：Spring Boot
                关键词：自动配置

                ### 简短回答
                简短回答。

                ### 详细回答
                详细回答。
                """);

        assertEquals("spring-boot-1", questions.get(0).id());
    }

    @Test
    void shouldRejectMalformedQuestionHeader() {
        assertThrows(IllegalArgumentException.class, () -> MarkdownQuestionParser.parse(
                "java-basic.md",
                "## 不是数字开头的题目\n"
        ));
    }
}
