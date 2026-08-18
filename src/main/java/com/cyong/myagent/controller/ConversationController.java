package com.cyong.myagent.controller;

import com.cyong.myagent.application.ConversationService;
import com.cyong.myagent.controller.dto.ChatRequest;
import com.cyong.myagent.controller.dto.ConversationChatResponse;
import com.cyong.myagent.controller.dto.ConversationDetailResponse;
import com.cyong.myagent.controller.dto.ConversationSummaryResponse;
import com.cyong.myagent.controller.dto.CreateConversationRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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
