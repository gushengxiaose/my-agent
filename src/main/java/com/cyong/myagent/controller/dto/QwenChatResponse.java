package com.cyong.myagent.controller.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "千问直连聊天响应")
public record QwenChatResponse(
        @Schema(description = "千问模型返回的回答")
        String answer
) {
}
