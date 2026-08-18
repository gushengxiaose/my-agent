package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class QuestionSearchServiceTest {
    @Autowired
    private QuestionSearchService questionSearchService;
    @Test
    void shouldSearchHashMapQuestion() {
        var result = questionSearchService.search("HashMap");

        assertFalse(result.isEmpty());
        assertTrue(result.get(0).title().contains("HashMap"));
    }

    @Test
    void shouldNotReturnMysqlForHashMapQuery() {
        var result = questionSearchService.search("HashMap");
        assertTrue(result.stream().noneMatch(q -> q.title().contains("MySQL")));
    }
    @Test
    void shouldRankConcurrentHashMapQuestionFirst() {
        var result = questionSearchService.search("ConcurrentHashMap");
        assertFalse(result.isEmpty());
        assertTrue(result.get(0).title().contains("ConcurrentHashMap"));
    }
}