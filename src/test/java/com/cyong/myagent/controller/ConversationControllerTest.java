package com.cyong.myagent.controller;

import com.cyong.myagent.application.ConversationReply;
import com.cyong.myagent.application.ConversationService;
import com.cyong.myagent.domain.QuestionReference;
import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMessage;
import com.cyong.myagent.domain.ConversationMode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

import static org.mockito.BDDMockito.given;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.context.annotation.Import(SseTasks.class)
@WebMvcTest(ConversationController.class)
class ConversationControllerTest {

    private static final String CONVERSATION_ID = "conversation-1";
    private static final Instant NOW = Instant.parse("2026-08-18T04:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConversationService conversationService;

    @Test
    void shouldReturnConversationList() throws Exception {
        given(conversationService.findAll()).willReturn(List.of(conversation()));

        mockMvc.perform(get("/api/conversations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(CONVERSATION_ID))
                .andExpect(jsonPath("$[0].title").value("HashMap 复习"))
                .andExpect(jsonPath("$[0].mode").value("interview"));
    }

    @Test
    void shouldCreateConversation() throws Exception {
        given(conversationService.create("general", "日常对话"))
                .willReturn(new Conversation(CONVERSATION_ID, "日常对话", ConversationMode.GENERAL, NOW, NOW));

        mockMvc.perform(post("/api/conversations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mode": "general",
                                  "title": "日常对话"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(CONVERSATION_ID))
                .andExpect(jsonPath("$.mode").value("general"));
    }

    @Test
    void shouldReturnConversationWithMessages() throws Exception {
        List<ConversationMessage> messages = List.of(
                new ConversationMessage(1L, CONVERSATION_ID, "user", "HashMap 是什么？", List.of(), NOW),
                new ConversationMessage(
                        2L,
                        CONVERSATION_ID,
                        "assistant",
                        "HashMap 是散列表实现。",
                        List.of(new QuestionReference(1L, "HashMap 的底层实现原理")),
                        NOW.plusMillis(1)
                )
        );
        given(conversationService.findById(CONVERSATION_ID)).willReturn(conversation());
        given(conversationService.findMessages(CONVERSATION_ID)).willReturn(messages);

        mockMvc.perform(get("/api/conversations/{conversationId}", CONVERSATION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[1].role").value("assistant"))
                .andExpect(jsonPath("$.messages[1].references[0].id").value(1));
    }

    @Test
    void shouldChatInsideConversation() throws Exception {
        given(conversationService.chat(CONVERSATION_ID, "HashMap 是什么？"))
                .willReturn(new ConversationReply(
                        "HashMap 是散列表实现。",
                        List.of(new QuestionReference(1L, "HashMap 的底层实现原理"))
                ));

        mockMvc.perform(post("/api/conversations/{conversationId}/chat", CONVERSATION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "HashMap 是什么？"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("HashMap 是散列表实现。"))
                .andExpect(jsonPath("$.references[0].title").value("HashMap 的底层实现原理"));
    }

    @Test
    void shouldStreamVisibleProgressAndAnswerWithoutChangingSyncEndpoint() throws Exception {
        ConversationReply reply = new ConversationReply(
                "run-1",
                "HashMap 是散列表实现。",
                List.of(new QuestionReference(1L, "HashMap 的底层实现原理")),
                false
        );
        given(conversationService.chat(eq(CONVERSATION_ID), eq("HashMap 是什么？"), any()))
                .willAnswer(invocation -> {
                    Consumer<com.cyong.myagent.application.ConversationProgress> progressListener =
                            invocation.getArgument(2);
                    progressListener.accept(new com.cyong.myagent.application.ConversationProgress(
                            "retrieval", "retrieving local question bank"));
                    return reply;
                });

        MvcResult result = mockMvc.perform(post("/api/conversations/{conversationId}/chat/stream", CONVERSATION_ID)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "message": "HashMap 是什么？"
                                }
                                """))
                .andExpect(request().asyncStarted())
                .andReturn();

        result.getAsyncResult(5_000);
        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("event:phase"),
                        org.hamcrest.Matchers.containsString("\"stage\":\"retrieval\""),
                        org.hamcrest.Matchers.containsString("retrieving local question bank"),
                        org.hamcrest.Matchers.containsString("event:answer"),
                        org.hamcrest.Matchers.containsString("HashMap"),
                        org.hamcrest.Matchers.containsString("event:done"),
                        org.hamcrest.Matchers.containsString("run-1")
                )));
    }

    @Test
    void shouldDeleteOneConversation() throws Exception {
        mockMvc.perform(delete("/api/conversations/{conversationId}", CONVERSATION_ID))
                .andExpect(status().isNoContent());

        verify(conversationService).delete(CONVERSATION_ID);
    }

    @Test
    void shouldDeleteAllConversations() throws Exception {
        mockMvc.perform(delete("/api/conversations"))
                .andExpect(status().isNoContent());

        verify(conversationService).deleteAll();
    }

    private Conversation conversation() {
        return new Conversation(
                CONVERSATION_ID,
                "HashMap 复习",
                ConversationMode.INTERVIEW,
                NOW,
                NOW
        );
    }
    @Test
    void rejectsOversizedInputBeforeBusinessCall() throws Exception {
        mockMvc.perform(post("/api/conversations/any/chat").contentType(MediaType.APPLICATION_JSON)
                .content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(
                        java.util.Map.of("message", "x".repeat(2001)))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        org.mockito.Mockito.verifyNoInteractions(conversationService);
    }

    @Test
    void sanitizesDependencyErrorsAndExposesStableRequestId() throws Exception {
        given(conversationService.findAll()).willThrow(new org.springframework.dao.DataAccessResourceFailureException(
                "jdbc:mysql://private-host password=secret /private/path"));
        mockMvc.perform(get("/api/conversations"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DEPENDENCY_UNAVAILABLE"))
                .andExpect(jsonPath("$.requestId").isString())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret"))));
    }
}
