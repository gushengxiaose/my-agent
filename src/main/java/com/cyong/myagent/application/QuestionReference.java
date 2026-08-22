package com.cyong.myagent.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "本地题库引用")
public record QuestionReference(
        @Schema(description = "稳定知识库 ID", example = "java-collection-1")
        String id,

        @Schema(description = "题目标题", example = "HashMap 的底层结构是什么？")
        String title,

        @Schema(description = "是否为 AI 生成的知识", example = "false")
        boolean aiGenerated
) {
    public QuestionReference(String id, String title) {
        this(id, title, false);
    }

    public QuestionReference(long id, String title) {
        this(String.valueOf(id), title, false);
    }

    public QuestionReference(String id, String title, boolean aiGenerated) {
        this.id = id;
        this.title = title;
        this.aiGenerated = aiGenerated;
    }

    public static QuestionReference from(com.cyong.myagent.domain.InterviewQuestion question) {
        return new QuestionReference(question.id(), question.title(), question.aiGenerated());
    }
}
