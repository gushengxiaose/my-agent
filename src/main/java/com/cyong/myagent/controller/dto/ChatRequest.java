package com.cyong.myagent.controller.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "聊天请求")
public record ChatRequest(
        @Schema(description = "用户输入的问题", example = "请用面试回答的方式解释 Java HashMap 的底层结构")
        @NotBlank(message = "message 不能为空")
        @jakarta.validation.constraints.Size(max = 2000)
        String message
) {
}
