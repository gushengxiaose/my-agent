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
    void shouldLoadTwentyQuestions() {
        var questions = questionRepository.findAll();
        var hashquestion = questions.stream().filter(question -> question.title().contains("HashMap")).findFirst();
        assertTrue(hashquestion.isPresent());
        assertEquals("Java 集合", hashquestion.get().category());
    }
}