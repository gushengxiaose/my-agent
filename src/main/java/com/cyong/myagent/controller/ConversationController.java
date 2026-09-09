package com.cyong.myagent.controller;

import com.cyong.myagent.application.ConversationService;
import com.cyong.myagent.application.ConversationProgress;
import com.cyong.myagent.application.ConversationReply;
import com.cyong.myagent.controller.dto.ChatRequest;
import com.cyong.myagent.controller.dto.ConversationChatResponse;
import com.cyong.myagent.controller.dto.ConversationDetailResponse;
import com.cyong.myagent.controller.dto.ConversationSummaryResponse;
import com.cyong.myagent.controller.dto.ConversationStreamAnswer;
import com.cyong.myagent.controller.dto.ConversationStreamDone;
import com.cyong.myagent.controller.dto.ConversationStreamError;
import com.cyong.myagent.controller.dto.ConversationStreamPhase;
import com.cyong.myagent.controller.dto.CreateConversationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/conversations")
@Tag(name = "持久化会话", description = "MySQL 保存完整记录，Redis 缓存最近上下文")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping
    @Operation(summary = "查询会话列表")
    public List<ConversationSummaryResponse> findAll() {
        return conversationService.findAll().stream()
                .map(ConversationSummaryResponse::from)
                .toList();
    }

    @PostMapping
    @Operation(summary = "创建会话")
    public ConversationSummaryResponse create(@Valid @RequestBody CreateConversationRequest request) {
        return ConversationSummaryResponse.from(conversationService.create(request.mode(), request.title()));
    }

    @GetMapping("/{conversationId}")
    @Operation(summary = "查询会话及消息")
    public ConversationDetailResponse findById(@PathVariable String conversationId) {
        return ConversationDetailResponse.from(
                conversationService.findById(conversationId),
                conversationService.findMessages(conversationId)
        );
    }

    @PostMapping("/{conversationId}/chat")
    @Operation(summary = "在会话中发送消息")
    public ConversationChatResponse chat(@PathVariable String conversationId,
                                         @Valid @RequestBody ChatRequest request) {
        return ConversationChatResponse.from(conversationService.chat(conversationId, request.message()));
    }

    @PostMapping(value = "/{conversationId}/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "以 SSE 流式发送消息", description = "发送可验证的处理阶段和增量回答，不暴露模型内部思维链")
    public SseEmitter chatStream(@PathVariable String conversationId,
                                 @Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(0L);
        CompletableFuture.runAsync(() -> streamChat(emitter, conversationId, request.message()));
        return emitter;
    }

    private void streamChat(SseEmitter emitter, String conversationId, String message) {
        try {
            ConversationReply reply = conversationService.chat(
                    conversationId,
                    message,
                    progress -> sendPhase(emitter, progress)
            );
            sendAnswer(emitter, reply.answer());
            send(emitter, "done", new ConversationStreamDone(
                    reply.runId(), reply.references(), reply.aiGenerated()
            ));
            emitter.complete();
        } catch (Exception exception) {
            try {
                send(emitter, "error", new ConversationStreamError(
                        exception.getMessage() == null ? "回答生成失败" : exception.getMessage()
                ));
            } catch (Exception ignored) {
                // The client may have disconnected before the error event was sent.
            }
            emitter.complete();
        }
    }

    private void sendPhase(SseEmitter emitter, ConversationProgress progress) {
        send(emitter, "phase", new ConversationStreamPhase(progress.stage(), progress.message()));
    }

    private void sendAnswer(SseEmitter emitter, String answer) {
        if (answer == null || answer.isEmpty()) {
            send(emitter, "answer", new ConversationStreamAnswer(""));
            return;
        }
        int chunkSize = 24;
        for (int start = 0; start < answer.length(); start += chunkSize) {
            int end = Math.min(start + chunkSize, answer.length());
            send(emitter, "answer", new ConversationStreamAnswer(answer.substring(start, end)));
        }
    }

    private void send(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data, MediaType.APPLICATION_JSON));
        } catch (IOException exception) {
            throw new IllegalStateException("流式回答发送失败", exception);
        }
    }

    @DeleteMapping("/{conversationId}")
    @Operation(summary = "删除会话")
    public ResponseEntity<Void> delete(@PathVariable String conversationId) {
        conversationService.delete(conversationId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    @Operation(summary = "清空全部会话")
    public ResponseEntity<Void> deleteAll() {
        conversationService.deleteAll();
        return ResponseEntity.noContent().build();
    }
}
