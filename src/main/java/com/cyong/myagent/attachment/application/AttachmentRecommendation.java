package com.cyong.myagent.attachment.application;

import java.util.List;

public record AttachmentRecommendation(
        String id,
        String title,
        String category,
        String difficulty,
        List<String> matchedKnowledgePoints
) {
    public AttachmentRecommendation {
        matchedKnowledgePoints = matchedKnowledgePoints == null
                ? List.of()
                : List.copyOf(matchedKnowledgePoints);
    }
}
