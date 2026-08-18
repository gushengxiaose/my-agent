package com.cyong.myagent.controller.dto;

import com.cyong.myagent.application.QuestionReference;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Java 面试问答响应")
public record ChatResponse(
        @Schema(description = "生成后的面试题答案")
        String answer,

        @Schema(description = "本次回答参考的本地题库题目")
        List<QuestionReference> references
) {
}
