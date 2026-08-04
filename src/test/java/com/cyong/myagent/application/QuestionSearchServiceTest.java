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
        var result = questionSearchService.findById(999L);

        assertTrue(result.isEmpty());
    }
}