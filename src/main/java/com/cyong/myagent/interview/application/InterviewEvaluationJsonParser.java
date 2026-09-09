package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class InterviewEvaluationJsonParser {

    private static final Pattern JSON_BLOCK = Pattern.compile("\\{.*}", Pattern.DOTALL);
    private final ObjectMapper objectMapper;

    public InterviewEvaluationJsonParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public InterviewEvaluation parseOrFallback(String raw,
                                               InterviewQuestion question,
                                               String userAnswer) {
        return parseOrFallback(raw, question,
                question == null ? "" : question.title(), userAnswer);
    }

    public InterviewEvaluation parseOrFallback(String raw,
                                               InterviewQuestion question,
                                               String askedQuestion,
                                               String userAnswer) {
        try {
            String json = extractJson(raw);
            InterviewEvaluationPayload payload = objectMapper.readValue(json, InterviewEvaluationPayload.class);
            InterviewEvaluation result = payload.toEvaluation();
            validate(result);
            return new InterviewEvaluation(
                    result.totalScore(), result.correctness(), result.completeness(),
                    result.principleDepth(), result.expression(),
                    result.coveredKnowledgePoints(), result.missingKnowledgePoints(),
                    result.misconceptions(), result.suggestions(), result.scoreReason(),
                    result.shortcomings(), result.recommendedAnswer(), result.needsFollowUp(),
                    result.recommendedFollowUpQuestion(),
                    normalizeReferences(result.references(), question)
            );
        } catch (Exception ignored) {
            return InterviewEvaluationSupport.deterministic(question, askedQuestion, userAnswer);
        }
    }

    private String extractJson(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("模型返回为空");
        }
        Matcher matcher = JSON_BLOCK.matcher(raw.replace("```json", "").replace("```", ""));
        if (!matcher.find()) {
            throw new IllegalArgumentException("模型返回不是 JSON");
        }
        return matcher.group();
    }

    private void validate(InterviewEvaluation evaluation) {
        if (evaluation.totalScore() < 0 || evaluation.totalScore() > 100
                || evaluation.correctness() < 0 || evaluation.correctness() > 100
                || evaluation.completeness() < 0 || evaluation.completeness() > 100
                || evaluation.principleDepth() < 0 || evaluation.principleDepth() > 100
                || evaluation.expression() < 0 || evaluation.expression() > 100) {
            throw new IllegalArgumentException("评分必须在 0 到 100 之间");
        }
        if (evaluation.scoreReason().isBlank()
                || evaluation.shortcomings().isEmpty()
                || evaluation.recommendedAnswer().isBlank()) {
            throw new IllegalArgumentException("评价必须包含评分依据、具体不足和参考回答");
        }
        if (evaluation.needsFollowUp()
                && evaluation.recommendedFollowUpQuestion().isBlank()) {
            throw new IllegalArgumentException("需要追问时必须给出追问问题");
        }
    }

    private java.util.List<String> normalizeReferences(java.util.List<String> references,
                                                        InterviewQuestion question) {
        if (references == null) {
            return java.util.List.of(question.id());
        }
        java.util.List<String> valid = references.stream()
                .filter(reference -> question.id().equals(reference))
                .distinct()
                .toList();
        return valid.isEmpty() ? java.util.List.of(question.id()) : valid;
    }

    private record InterviewEvaluationPayload(
            int totalScore,
            int correctness,
            int completeness,
            int principleDepth,
            int expression,
            java.util.List<String> coveredKnowledgePoints,
            java.util.List<String> missingKnowledgePoints,
            java.util.List<String> misconceptions,
            java.util.List<String> suggestions,
            String scoreReason,
            java.util.List<String> shortcomings,
            String recommendedAnswer,
            boolean needsFollowUp,
            String recommendedFollowUpQuestion,
            java.util.List<String> references
    ) {
        InterviewEvaluation toEvaluation() {
            return new InterviewEvaluation(totalScore, correctness, completeness, principleDepth,
                    expression, coveredKnowledgePoints, missingKnowledgePoints, misconceptions,
                    suggestions, scoreReason, shortcomings, recommendedAnswer,
                    needsFollowUp, recommendedFollowUpQuestion, references);
        }
    }
}
