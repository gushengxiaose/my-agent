package com.cyong.myagent.domain;

import java.util.List;

public record InterviewQuestion(String id,
                                int displayOrder,
                                String sourceFile,
                                String title,
                                String category,
                                String difficult,
                                List<String> tags,
                                List<String> keywords,
                                String shortAnswer,
                                String detailedAnswer,
                                boolean aiGenerated){
    public InterviewQuestion{
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("knowledgeId 不能为空");
        }
        if (displayOrder <= 0) {
            throw new IllegalArgumentException("题目序号必须大于 0");
        }
        if (sourceFile == null || sourceFile.isBlank()) {
            throw new IllegalArgumentException("sourceFile 不能为空");
        }
        tags = tags == null ? List.of() : List.copyOf(tags);
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }

    public InterviewQuestion(long id,
                             String title,
                             String category,
                             String difficult,
                             List<String> tags,
                             List<String> keywords,
                             String shortAnswer,
                             String detailedAnswer) {
        this(String.valueOf(id), (int) id, "test", title, category, difficult,
                tags, keywords, shortAnswer, detailedAnswer);
    }

    public InterviewQuestion(String id,
                             int displayOrder,
                             String sourceFile,
                             String title,
                             String category,
                             String difficult,
                             List<String> tags,
                             List<String> keywords,
                             String shortAnswer,
                             String detailedAnswer) {
        this(id, displayOrder, sourceFile, title, category, difficult,
                tags, keywords, shortAnswer, detailedAnswer, false);
    }

}
