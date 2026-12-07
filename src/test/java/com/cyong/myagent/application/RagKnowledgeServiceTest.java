package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RagKnowledgeServiceTest {
    @Autowired
    RagKnowledgeService ragKnowledgeService;
    @Test
    void shouldRetrieveHashMapForHashMapQuery() {
        var result = ragKnowledgeService.retrieveQuestion("HashMap 的底层结构是什么？");

        assertFalse(result.isEmpty());
        assertTrue(result.get(0).title().contains("HashMap"));
    }
    @Test
    void shouldNotRetrieveMysqlForHashMapQuery() {
        var result = ragKnowledgeService.retrieveQuestion("HashMap 的底层结构是什么？");

        assertTrue(result.stream().noneMatch(q -> q.title().contains("MySQL")));
    }
    @Test
    void shouldReturnEmptyWhenQueryIsOutOfKnowledgeBase() {
        var result = ragKnowledgeService.retrieveQuestion("操作系统中死锁是什么？");

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnEmptyForJavaScriptDespiteJavaPrefix() {
        var result = ragKnowledgeService.retrieveQuestion("JavaScript 的事件循环机制是什么？");

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldRetrieveDistributedLockForNaturalLanguageVariant() {
        var result = ragKnowledgeService.retrieveQuestion("分布式环境下如何实现一把锁？");

        assertFalse(result.isEmpty());
        assertTrue(result.stream()
                .anyMatch(question -> question.id().equals("distributed-system-6")
                        || question.id().equals("redis-5")));
    }

    @Test
    void shouldNotReuseRedisCacheQuestionForUnknownRedisQuestion() {
        var result = ragKnowledgeService.retrieveQuestion("redis保存缓存时中文乱码是什么原因");

        assertTrue(result.isEmpty());
        assertTrue(ragKnowledgeService.retrieveQuestion("Redis 缓存 中文乱码是什么原因").isEmpty());
    }

    @Test
    void shouldStillRetrieveKnownRedisQuestionWithSpecificConcept() {
        var result = ragKnowledgeService.retrieveQuestion("Redis 的缓存穿透怎么解决？");

        assertFalse(result.isEmpty());
        assertTrue(result.stream().anyMatch(question -> question.id().equals("redis-4")));
    }

    @Test
    void shouldRetrieveKnownRedisTitleQuestion() {
        var result = ragKnowledgeService.retrieveQuestion("Redis 为什么这么快？");

        assertFalse(result.isEmpty());
        assertEquals("redis-1", result.get(0).id());
    }

    @Test
    void shouldRetrieveThreadPoolForThreadPoolQuery() {
        var result = ragKnowledgeService.retrieveQuestion("线程池的核心参数有哪些？");

        assertFalse(result.isEmpty());
        assertTrue(result.get(0).title().contains("线程池"));
    }

    @Test
    void shouldSelectKnowledgeTitleForJavaBasicQuestionGeneration() {
        var result = ragKnowledgeService.selectQuestionsForGeneration("给出一道Java基础面试题");

        assertFalse(result.isEmpty());
        assertEquals("java-basic", result.get(0).sourceFile());
        assertTrue(result.get(0).category().contains("Java 基础"));
        assertFalse(result.get(0).title().contains("代码"));
    }
    @Test
    void shouldRetainChineseIntentAndRankTheRequestedQuestion() {
        assertEquals("spring-12", ragKnowledgeService.retrieveQuestion("Spring 事务的传播行为有哪些？").get(0).id());
        assertEquals("mysql-4", ragKnowledgeService.retrieveQuestion("MySQL 常见的索引类型有哪些？").get(0).id());
        assertEquals("distributed-system-7", ragKnowledgeService.retrieveQuestion("为什么系统要引入消息队列？").get(0).id());
    }

    @Test
    void genericGenerationUsesExistingJavaQuestions() {
        var questions = ragKnowledgeService.selectQuestionsForGeneration("给出一道题");
        assertFalse(questions.isEmpty());
        assertTrue(questions.stream().allMatch(q -> q.sourceFile().startsWith("java-")));
    }
}
