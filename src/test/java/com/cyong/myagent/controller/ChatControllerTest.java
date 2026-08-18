package com.cyong.myagent.controller;

import com.cyong.myagent.application.AskQuestionService;
import com.cyong.myagent.application.ChatAnswer;
import com.cyong.myagent.application.QuestionReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatController.class)
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AskQuestionService askQuestionService;

    @Test
    void shouldReturnAnswerWhenMessageMatchesQuestion() throws Exception {
        given(askQuestionService.ask("HashMap 的底层结构是什么？"))
                .willReturn(new ChatAnswer(
                        "HashMap 底层由数组、链表和红黑树组成。",
                        List.of(new QuestionReference(1L, "HashMap 的底层实现原理是什么？（JDK 1.8）"))
                ));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "HashMap 的底层结构是什么？"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("HashMap 底层由数组、链表和红黑树组成。"))
                .andExpect(jsonPath("$.references[0].id").value(1))
                .andExpect(jsonPath("$.references[0].title").value("HashMap 的底层实现原理是什么？（JDK 1.8）"));
    }

    @Test
    void shouldReturnBadRequestWhenMessageIsBlank() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andReturn();

        verifyNoInteractions(askQuestionService);
    }

    @Test
    void shouldReturnEmptyReferencesWhenNoKnowledgeMatched() throws Exception {
        given(askQuestionService.ask("完全不存在的问题xxx"))
                .willReturn(new ChatAnswer(
                        "抱歉，我没有找到相关的面试题目。",
                        List.of()
                ));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "完全不存在的问题xxx"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("抱歉，我没有找到相关的面试题目。"))
                .andExpect(jsonPath("$.references").isArray())
                .andExpect(jsonPath("$.references").isEmpty());
    }
}