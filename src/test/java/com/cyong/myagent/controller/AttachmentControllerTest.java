package com.cyong.myagent.controller;

import com.cyong.myagent.attachment.application.AttachmentAnalysisResult;
import com.cyong.myagent.attachment.application.AttachmentAnalysisService;
import com.cyong.myagent.attachment.application.AttachmentProgress;
import com.cyong.myagent.attachment.application.AttachmentRecommendation;
import com.cyong.myagent.attachment.domain.AttachmentType;
import com.cyong.myagent.domain.QuestionReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.context.annotation.Import(SseTasks.class)
@WebMvcTest(AttachmentController.class)
class AttachmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttachmentAnalysisService attachmentAnalysisService;

    @Test
    void shouldAnalyzeMultipartAttachment() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.txt", "text/plain", "Java Redis".getBytes());
        given(attachmentAnalysisService.analyze(any(), eq("根据简历推荐面试题"), eq("conversation-1")))
                .willReturn(new AttachmentAnalysisResult(
                        "run-1",
                        AttachmentType.RESUME,
                        "resume.txt",
                        "Java Redis",
                        List.of("Java", "Redis"),
                        List.of(new AttachmentRecommendation(
                                "redis-1", "Redis 缓存击穿如何解决？", "Redis", "中等", List.of("Redis"))),
                        List.of(),
                        0,
                        "推荐 Redis 面试题",
                        List.of(new QuestionReference("redis-1", "Redis 缓存击穿如何解决？")),
                        true
                ));

        mockMvc.perform(multipart("/api/attachments/analyze")
                        .file(file)
                        .param("instruction", "根据简历推荐面试题")
                        .param("conversationId", "conversation-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detectedType").value("RESUME"))
                .andExpect(jsonPath("$.knowledgePoints[1]").value("Redis"))
                .andExpect(jsonPath("$.recommendations[0].id").value("redis-1"))
                .andExpect(jsonPath("$.pendingKnowledgeCount").value(0));
    }

    @Test
    void shouldStreamAttachmentProgressAndAnswer() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.txt", "text/plain", "Java Redis".getBytes());
        AttachmentAnalysisResult result = new AttachmentAnalysisResult(
                "run-1",
                AttachmentType.RESUME,
                "resume.txt",
                "Java Redis",
                List.of("Java", "Redis"),
                List.of(),
                List.of(),
                0,
                "Recommended interview questions",
                List.of(),
                true
        );
        given(attachmentAnalysisService.analyze(any(), eq("根据简历推荐面试题"),
                eq("conversation-1"), any())).willAnswer(invocation -> {
                    Consumer<AttachmentProgress> progressListener = invocation.getArgument(3);
                    progressListener.accept(new AttachmentProgress("extraction", "extracting attachment text"));
                    return result;
                });

        MvcResult mvcResult = mockMvc.perform(multipart("/api/attachments/analyze/stream")
                        .file(file)
                        .param("instruction", "根据简历推荐面试题")
                        .param("conversationId", "conversation-1")
                        .accept(org.springframework.http.MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted())
                .andReturn();

        mvcResult.getAsyncResult(5_000);
        mockMvc.perform(asyncDispatch(mvcResult))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(org.springframework.http.MediaType.TEXT_EVENT_STREAM))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("event:phase"),
                        org.hamcrest.Matchers.containsString("\"stage\":\"extraction\""),
                        org.hamcrest.Matchers.containsString("extracting attachment text"),
                        org.hamcrest.Matchers.containsString("event:answer"),
                        org.hamcrest.Matchers.containsString("Recommended interview questions"),
                        org.hamcrest.Matchers.containsString("event:done"),
                        org.hamcrest.Matchers.containsString("run-1")
                )));
    }
}
