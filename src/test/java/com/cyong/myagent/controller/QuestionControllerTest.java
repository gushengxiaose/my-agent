package com.cyong.myagent.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class QuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturnAllQuestions() throws Exception {
        mockMvc.perform(get("/api/questions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(214)));
    }

    @Test
    void shouldSearchQuestionsByKeyword() throws Exception {
        mockMvc.perform(get("/api/questions").param("keyword", "HashMap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$[0].title").value(containsString("HashMap")));
    }

    @Test
    void shouldReturnQuestionById() throws Exception {
        mockMvc.perform(get("/api/questions/java-collection-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("java-collection-1"));
    }

    @Test
    void shouldReturnNotFoundWhenQuestionIdDoesNotExist() throws Exception {
        mockMvc.perform(get("/api/questions/unknown-999"))
                .andExpect(status().isNotFound());
    }
}
