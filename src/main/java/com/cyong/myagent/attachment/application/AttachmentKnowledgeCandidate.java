package com.cyong.myagent.attachment.application;

import java.util.List;

public record AttachmentKnowledgeCandidate(
        String title,
        String category,
        String difficulty,
        List<String> tags,
        List<String> keywords,
        String shortAnswer,
        String detailedAnswer
) {
    public AttachmentKnowledgeCandidate {
        tags = tags == null ? List.of() : List.copyOf(tags);
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }
}
