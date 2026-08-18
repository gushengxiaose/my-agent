package com.cyong.myagent.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "本地题库引用")
public record QuestionReference(
        @Schema(description = "题目 ID", example = "1")
        long id,

        @Schema(description = "题目标题", example = "HashMap 的底层结构是什么？")
        String title
) {
}
