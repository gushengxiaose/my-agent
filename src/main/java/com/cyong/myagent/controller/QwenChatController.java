package com.cyong.myagent.controller;

import com.cyong.myagent.application.QwenChatService;
import com.cyong.myagent.controller.dto.ChatRequest;
import com.cyong.myagent.controller.dto.QwenChatResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/qwen")
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "dashscope")
@Tag(name = "千问直连对话", description = "直接调用千问模型，适合先验证大模型是否接通")
public class QwenChatController {

    private final QwenChatService qwenChatService;

    public QwenChatController(QwenChatService qwenChatService) {
        this.qwenChatService = qwenChatService;
    }

    @PostMapping("/chat")
    @Operation(summary = "千问直连聊天", description = "不走本地题库，直接把用户输入发送给千问模型")
    public QwenChatResponse chat(@Valid @RequestBody ChatRequest chatRequest) {
        String answer = qwenChatService.chat(chatRequest.message());
        return new QwenChatResponse(answer);
    }
}
