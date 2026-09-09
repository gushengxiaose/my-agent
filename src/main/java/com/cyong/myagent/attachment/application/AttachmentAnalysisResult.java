package com.cyong.myagent.attachment.application;

import com.cyong.myagent.attachment.domain.AttachmentType;
import com.cyong.myagent.application.QuestionReference;

import java.util.List;

public record AttachmentAnalysisResult(
        String runId,
        AttachmentType detectedType,
        String fileName,
        String extractedTextPreview,
        List<String> knowledgePoints,
        List<AttachmentRecommendation> recommendations,
        List<String> pendingKnowledgeIds,
        int pendingKnowledgeCount,
        String answer,
        List<QuestionReference> references,
        boolean aiGenerated
) {
    public AttachmentAnalysisResult {
        knowledgePoints = knowledgePoints == null ? List.of() : List.copyOf(knowledgePoints);
        recommendations = recommendations == null ? List.of() : List.copyOf(recommendations);
        pendingKnowledgeIds = pendingKnowledgeIds == null ? List.of() : List.copyOf(pendingKnowledgeIds);
        pendingKnowledgeCount = pendingKnowledgeIds.size();
        references = references == null ? List.of() : List.copyOf(references);
    }
}
