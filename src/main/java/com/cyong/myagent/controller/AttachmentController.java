package com.cyong.myagent.controller;

import com.cyong.myagent.attachment.application.AttachmentAnalysisResult;
import com.cyong.myagent.attachment.application.AttachmentAnalysisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

@RestController
@RequestMapping("/api/attachments")
@Tag(name = "附件分析", description = "识别职位图、简历和面试资料，并衔接题库推荐或知识审核")
public class AttachmentController {

    @org.springframework.beans.factory.annotation.Autowired private SseTasks sseTasks;

    private final AttachmentAnalysisService attachmentAnalysisService;

    public AttachmentController(AttachmentAnalysisService attachmentAnalysisService) {
        this.attachmentAnalysisService = attachmentAnalysisService;
    }

    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传并分析职位图、简历或面试知识资料")
    public AttachmentAnalysisResult analyze(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "instruction", defaultValue = "") @jakarta.validation.constraints.Size(max = 4000) String instruction,
            @RequestParam(value = "conversationId", required = false) String conversationId) {
        return attachmentAnalysisService.analyze(file, instruction, conversationId);
    }

    @PostMapping(value = "/analyze/stream",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "以 SSE 流式分析附件", description = "发送附件处理阶段和增量分析结果")
    public SseEmitter analyzeStream(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "instruction", defaultValue = "") @jakarta.validation.constraints.Size(max = 4000) String instruction,
            @RequestParam(value = "conversationId", required = false) String conversationId) {
        MultipartFile bufferedFile = buffer(file);
        return sseTasks.start(emitter -> streamAnalysis(emitter, bufferedFile, instruction, conversationId));
    }

    private void streamAnalysis(SseEmitter emitter,
                                MultipartFile file,
                                String instruction,
                                String conversationId) {
        try {
            AttachmentAnalysisResult result = attachmentAnalysisService.analyze(
                    file,
                    instruction,
                    conversationId,
                    progress -> send(emitter, "phase", progress)
            );
            sendAnswer(emitter, result.answer());
            send(emitter, "done", result);
            emitter.complete();
        } catch (Exception exception) {
            try {
                send(emitter, "error", new AttachmentStreamError(
                        ApiErrors.publicMessage(exception)
                ));
            } catch (Exception ignored) {
                // The client may have disconnected before the error event was sent.
            }
            emitter.complete();
        }
    }

    private void sendAnswer(SseEmitter emitter, String answer) {
        if (answer == null || answer.isEmpty()) {
            send(emitter, "answer", new AttachmentStreamAnswer(""));
            return;
        }
        int chunkSize = 24;
        for (int start = 0; start < answer.length(); start += chunkSize) {
            int end = Math.min(start + chunkSize, answer.length());
            send(emitter, "answer", new AttachmentStreamAnswer(answer.substring(start, end)));
        }
    }

    private void send(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data, MediaType.APPLICATION_JSON));
        } catch (IOException exception) {
            throw new IllegalStateException("附件分析流发送失败", exception);
        }
    }

    private MultipartFile buffer(MultipartFile file) {
        try {
            return new BufferedMultipartFile(
                    file.getName(),
                    file.getOriginalFilename(),
                    file.getContentType(),
                    file.getBytes()
            );
        } catch (IOException exception) {
            throw new IllegalArgumentException("无法读取上传附件", exception);
        }
    }

    private static final class BufferedMultipartFile implements MultipartFile {

        private final String name;
        private final String originalFilename;
        private final String contentType;
        private final byte[] content;

        private BufferedMultipartFile(String name,
                                      String originalFilename,
                                      String contentType,
                                      byte[] content) {
            this.name = name;
            this.originalFilename = originalFilename;
            this.contentType = contentType;
            this.content = content.clone();
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content.length == 0;
        }

        @Override
        public long getSize() {
            return content.length;
        }

        @Override
        public byte[] getBytes() {
            return content.clone();
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(File destination) throws IOException {
            Files.write(destination.toPath(), content);
        }
    }

    private record AttachmentStreamAnswer(String content) {
    }

    private record AttachmentStreamError(String message) {
    }
}
