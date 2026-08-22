package com.cyong.myagent.application;

import com.cyong.myagent.application.QuestionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class QuestionRepositoryTest {

    @Autowired
    private QuestionRepository questionRepository;

    @Test
    void shouldLoadAllKnowledgeFiles() {
        var questions = questionRepository.findAll();
        var hashquestion = questions.stream().filter(question -> question.title().contains("HashMap")).findFirst();
        assertTrue(hashquestion.isPresent());
        assertEquals("Java 集合", hashquestion.get().category());
        assertEquals(107, questions.size());
        assertTrue(questions.stream().anyMatch(question -> question.id().equals("java-basic-1")));
        assertTrue(questions.stream().anyMatch(question -> question.id().equals("redis-8")));
        assertTrue(questions.stream().anyMatch(question -> question.id().equals("java-collection-9")));
        assertTrue(questions.stream().anyMatch(question -> question.id().equals("jvm-16")));
        assertTrue(questions.stream().anyMatch(question -> question.id().equals("spring-14")));
        assertTrue(questions.stream().noneMatch(question -> question.sourceFile().equals("Java-interview-question")));
        assertEquals(107, questions.stream().map(question -> question.id()).distinct().count());
    }
}
