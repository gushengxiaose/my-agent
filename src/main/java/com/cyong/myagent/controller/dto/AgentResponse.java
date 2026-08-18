package com.cyong.myagent.controller.dto;

import com.cyong.myagent.application.AgentIntent;
import com.cyong.myagent.application.QuestionReference;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Agent 聊天响应")
public record AgentResponse(
        @Schema(description = "意图类型", example = "JAVA_INTERVIEW")
        AgentIntent intent,

        @Schema(description = "回复内容")
        String answer,

        @Schema(description = "引用的题目")
        List<QuestionReference> references
) {
}