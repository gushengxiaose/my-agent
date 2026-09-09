package com.cyong.myagent.attachment.application;

import com.cyong.myagent.attachment.domain.AttachmentType;

import java.util.List;

public record AttachmentContentAnalysis(
        AttachmentType type,
        String summary,
        List<String> knowledgePoints,
        List<AttachmentKnowledgeCandidate> candidates
) {
    public AttachmentContentAnalysis {
        type = type == null ? AttachmentType.UNKNOWN : type;
        summary = summary == null ? "" : summary.trim();
        knowledgePoints = knowledgePoints == null ? List.of() : List.copyOf(knowledgePoints);
        candidates = candidates == null ? List.of() : List.copyOf(candidates);
    }
}
