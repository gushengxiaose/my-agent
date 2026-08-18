package com.cyong.myagent.controller.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateConversationRequest(
        @NotBlank(message = "mode 不能为空")
        String mode,

        @Size(max = 200, message = "title 不能超过 200 个字符")
        String title
) {
}
