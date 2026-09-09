package com.cyong.myagent.interview.domain;

import java.util.List;

/**
 * A structured, bounded evaluation result. Keeping this object independent
 * from the model response makes persistence and deterministic tests simple.
 */
public record InterviewEvaluation(
        int totalScore,
        int correctness,
        int completeness,
        int principleDepth,
        int expression,
        List<String> coveredKnowledgePoints,
        List<String> missingKnowledgePoints,
        List<String> misconceptions,
        List<String> suggestions,
        String scoreReason,
        List<String> shortcomings,
        String recommendedAnswer,
        boolean needsFollowUp,
        String recommendedFollowUpQuestion,
        List<String> references
) {
    public InterviewEvaluation {
        totalScore = score(totalScore);
        correctness = score(correctness);
        completeness = score(completeness);
        principleDepth = score(principleDepth);
        expression = score(expression);
        coveredKnowledgePoints = immutable(coveredKnowledgePoints);
        missingKnowledgePoints = immutable(missingKnowledgePoints);
        misconceptions = immutable(misconceptions);
        suggestions = immutable(suggestions);
        scoreReason = normalizeText(scoreReason);
        shortcomings = immutable(shortcomings);
        recommendedAnswer = normalizeText(recommendedAnswer);
        references = immutable(references);
        recommendedFollowUpQuestion = recommendedFollowUpQuestion == null
                ? ""
                : recommendedFollowUpQuestion.trim();
    }

    /**
     * Keeps callers that only provide the original evaluation fields source-compatible.
     * New evaluators should populate the explanation and reference-answer fields.
     */
    public InterviewEvaluation(int totalScore, int correctness, int completeness,
                               int principleDepth, int expression,
                               List<String> coveredKnowledgePoints,
                               List<String> missingKnowledgePoints,
                               List<String> misconceptions,
                               List<String> suggestions,
                               boolean needsFollowUp,
                               String recommendedFollowUpQuestion,
                               List<String> references) {
        this(totalScore, correctness, completeness, principleDepth, expression,
                coveredKnowledgePoints, missingKnowledgePoints, misconceptions, suggestions,
                "", List.of(), "", needsFollowUp, recommendedFollowUpQuestion, references);
    }

    public static InterviewEvaluation empty() {
        return new InterviewEvaluation(0, 0, 0, 0, 0,
                List.of(), List.of(), List.of(), List.of(), false, "", List.of());
    }

    public InterviewEvaluation endFollowUp(String reason) {
        String suffix = reason == null || reason.isBlank() ? "" : " " + reason.trim();
        return new InterviewEvaluation(totalScore, correctness, completeness, principleDepth,
                expression, coveredKnowledgePoints, missingKnowledgePoints, misconceptions,
                suggestions, scoreReason + suffix, shortcomings, recommendedAnswer,
                false, "", references);
    }

    private static int score(int value) {
        return Math.max(0, Math.min(100, value));
    }

    private static String normalizeText(String value) {
        return value == null ? "" : value.trim();
    }

    private static List<String> immutable(List<String> values) {
        return values == null ? List.of() : values.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }
}
