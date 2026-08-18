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
        assertEquals(1L, result.references().get(0).id());
        assertTrue(result.references().get(0).title().contains("HashMap"));

        verify(ragKnowledgeService).retrieveQuestion("HashMap 的底层结构是什么？");
        verify(answerGenerator).generate("HashMap 的底层结构是什么？", List.of(question));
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