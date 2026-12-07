package com.cyong.myagent.interview.application;

import com.cyong.myagent.infrastructure.persistence.InterviewTurnEntity;
import com.cyong.myagent.interview.domain.InterviewEvaluation;

import java.time.Instant;

public record InterviewTurnView(
        String id,
        int sequenceNo,
        String knowledgeId,
        String questionTitle,
        String questionText,
        String category,
        String difficulty,
        boolean followUp,
        String userAnswer,
        String status,
        InterviewEvaluation evaluation,
        Instant askedAt,
        Instant answeredAt,
        Instant evaluatedAt
) {
    public static InterviewTurnView from(InterviewTurnEntity entity, InterviewJsonCodec codec) {
        InterviewEvaluation evaluation = entity.getTotalScore() == null ? null : new InterviewEvaluation(
                entity.getTotalScore(), entity.getCorrectnessScore(), entity.getCompletenessScore(),
                entity.getPrincipleDepthScore(), entity.getExpressionScore(),
                codec.readStrings(entity.getCoveredKnowledgeJson()),
                codec.readStrings(entity.getMissingKnowledgeJson()),
                codec.readStrings(entity.getMisconceptionsJson()),
                codec.readStrings(entity.getSuggestionsJson()),
                entity.getScoreReason(),
                codec.readStrings(entity.getShortcomingsJson()),
                entity.getRecommendedAnswer(),
                Boolean.TRUE.equals(entity.getNeedsFollowUp()), entity.getFollowUpQuestion(),
                codec.readStrings(entity.getReferenceIdsJson()), entity.getEvaluationSource(), entity.getFallbackReason());
        return new InterviewTurnView(entity.getId(), entity.getSequenceNo(), entity.getKnowledgeId(),
                entity.getQuestionTitle(), entity.getQuestionText(), entity.getCategory(),
                entity.getDifficulty(), entity.isFollowUp(), entity.getUserAnswer(),
                entity.getStatus().name(), evaluation, entity.getAskedAt(), entity.getAnsweredAt(),
                entity.getEvaluatedAt());
    }
}
