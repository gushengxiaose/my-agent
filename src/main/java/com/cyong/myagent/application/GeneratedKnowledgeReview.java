package com.cyong.myagent.application;

import java.time.Instant;
import java.util.List;

public record GeneratedKnowledgeReview(
        String id,
        String title,
        String category,
        String shortAnswer,
        String detailedAnswer,
        List<String> tags,
        List<String> keywords,
        KnowledgeReviewStatus status,
        Instant createdAt,
        String reviewedBy,
        Instant reviewedAt
) {
    public GeneratedKnowledgeReview {
        tags = tags == null ? List.of() : List.copyOf(tags);
        keywords = keywords == null ? List.of() : List.copyOf(keywords);
    }
}
