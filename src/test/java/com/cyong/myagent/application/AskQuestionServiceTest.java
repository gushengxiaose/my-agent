package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@SpringBootTest
class AskQuestionServiceTest {
    private final RagKnowledgeService ragKnowledgeService = mock(RagKnowledgeService.class);
    private final AnswerGenerator answerGenerator = mock(AnswerGenerator.class);
    private final AskQuestionService askQuestionService = new AskQuestionService(ragKnowledgeService, answerGenerator);

    @Test
    void shouldUseRagQuestionsToGenerateAnswer() {
        var question = new InterviewQuestion(
                1L,
                "HashMap 的底层原理是什么？",
                "Java 集合",
                "中等",
                List.of("HashMap", "集合"),
                List.of("HashMap", "数组", "链表", "红黑树"),
                "HashMap 的底层采用数组、链表和红黑树。",
                "JDK1.8 中HashMap使用数组 + 链表 + 红黑树。"
        );
        given(ragKnowledgeService.retrieveQuestion("HashMap 的底层结构是什么？"))
                .willReturn(List.of(question));

        given(answerGenerator.generate("HashMap 的底层结构是什么？", List.of(question)))
                .willReturn("这是基于 RAG 上下文生成的回答。");

        ChatAnswer result = askQuestionService.ask("HashMap 的底层结构是什么？");

        assertEquals("这是基于 RAG 上下文生成的回答。", result.answer());
        assertEquals(1, result.references().size());
        assertEquals("1", result.references().get(0).id());
        assertTrue(result.references().get(0).title().contains("HashMap"));

        verify(ragKnowledgeService).retrieveQuestion("HashMap 的底层结构是什么？");
        verify(answerGenerator).generate("HashMap 的底层结构是什么？", List.of(question));
    }

    @Test
    void shouldReturnOneKnowledgeQuestionWithoutCallingModel() {
        var question = new InterviewQuestion(
                1L,
                "Java 中的八种基本数据类型分别是什么？它们的包装类有哪些？",
                "Java 基础",
                "简单",
                List.of("基本数据类型", "包装类"),
                List.of("byte", "short", "int", "long"),
                "Java 有八种基本数据类型。",
                "需要说明八种类型及其包装类。"
        );
        given(ragKnowledgeService.selectQuestionsForGeneration("给出一道Java基础面试题"))
                .willReturn(List.of(question));

        ChatAnswer result = askQuestionService.ask("给出一道Java基础面试题");

        assertEquals("面试题：\nJava 中的八种基本数据类型分别是什么？它们的包装类有哪些？\n\n请你先作答，我会根据你的回答继续追问和点评。", result.answer());
        assertEquals(1, result.references().size());
        verifyNoInteractions(answerGenerator);
    }

    @Test
    void shouldSelectKnowledgeQuestionWithoutCallingModelWhenVectorSearchMisses() {
        var question = new InterviewQuestion(
                1L,
                "Java 中的抽象类和接口有什么区别？什么时候使用抽象类，什么时候使用接口？",
                "Java 基础",
                "中等",
                List.of("抽象类", "接口"),
                List.of("单继承", "多实现"),
                "抽象类和接口分别表达公共实现与能力契约。",
                "抽象类适合共享状态和实现，接口适合定义能力契约。"
        );
        given(ragKnowledgeService.selectQuestionsForGeneration("给出一道Java基础面试题"))
                .willReturn(List.of(question));

        ChatAnswer result = askQuestionService.ask("给出一道Java基础面试题");

        assertTrue(result.answer().startsWith("面试题：\n"));
        assertFalse(result.answer().contains("```"));
        assertTrue(result.answer().contains("抽象类和接口有什么区别"));
        verifyNoInteractions(answerGenerator);
    }

    @Test
    void shouldGenerateExplanationWhenQuestionRequestAlsoAsksForAnswer() {
        var question = new InterviewQuestion(
                1L,
                "Java 中的八种基本数据类型分别是什么？它们的包装类有哪些？",
                "Java 基础",
                "简单",
                List.of("基本数据类型", "包装类"),
                List.of("byte", "short", "int", "long"),
                "Java 有八种基本数据类型。",
                "需要说明八种类型及其包装类。"
        );
        given(ragKnowledgeService.retrieveQuestion("给出一道Java基础面试题并解析答案"))
                .willReturn(List.of(question));
        given(answerGenerator.generate("给出一道Java基础面试题并解析答案", List.of(question)))
                .willReturn("这是题目解析。");

        ChatAnswer result = askQuestionService.ask("给出一道Java基础面试题并解析答案");

        assertEquals("这是题目解析。", result.answer());
        verify(answerGenerator).generate("给出一道Java基础面试题并解析答案", List.of(question));
    }
    @Test
    void shouldReturnFallbackWhenRagFindsNothing() {
        given(ragKnowledgeService.retrieveQuestion("完全不存在的问题xxx"))
                .willReturn(List.of());

        ChatAnswer result = askQuestionService.ask("完全不存在的问题xxx");

        assertTrue(result.answer().contains("没有找到"));
        assertTrue(result.references().isEmpty());

        verifyNoInteractions(answerGenerator);
    }

    @Test
    void shouldRejectBlankMessage() {
        assertThrows(IllegalArgumentException.class, () -> askQuestionService.ask(" "));
    }

    @Test
    void shouldReturnFallbackWhenQueryIsOutOfKnowledgeBase() {
        given(ragKnowledgeService.retrieveQuestion("操作系统中死锁是什么？"))
                .willReturn(List.of());

        ChatAnswer result = askQuestionService.ask("操作系统中死锁是什么？");

        assertTrue(result.answer().contains("没有找到"));
        assertTrue(result.references().isEmpty());

        verifyNoInteractions(answerGenerator);
    }
}
