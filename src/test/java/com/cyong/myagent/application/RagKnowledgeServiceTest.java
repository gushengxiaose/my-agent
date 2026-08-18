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
    void shouldRetrieveThreadPoolForThreadPoolQuery() {
        var result = ragKnowledgeService.retrieveQuestion("线程池的核心参数有哪些？");

        assertFalse(result.isEmpty());
        assertTrue(result.get(0).title().contains("线程池"));
    }
}