package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.cyong.myagent.interview.domain.EvaluationSource;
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
            JsonNode tree = objectMapper.readTree(json);
            validatePayload(tree);
            InterviewEvaluationPayload payload = objectMapper.treeToValue(tree, InterviewEvaluationPayload.class);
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
            return InterviewEvaluationSupport.deterministic(question, askedQuestion, userAnswer)
                    .withSource(EvaluationSource.FALLBACK, "INVALID_MODEL_OUTPUT");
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

    private void validatePayload(JsonNode tree) {
        if (tree == null || !tree.isObject()) throw new IllegalArgumentException("需要 JSON 对象");
        for (String field : java.util.List.of("totalScore", "correctness", "completeness", "principleDepth", "expression")) {
            JsonNode value = tree.get(field);
            if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()
                    || value.intValue() < 0 || value.intValue() > 100) {
                throw new IllegalArgumentException("缺失或非法评分字段: " + field);
            }
        }
        for (String field : java.util.List.of("coveredKnowledgePoints", "missingKnowledgePoints",
                "misconceptions", "suggestions", "shortcomings", "references")) {
            JsonNode values = tree.get(field);
            if (values == null || !values.isArray()) throw new IllegalArgumentException("缺失列表: " + field);
            for (JsonNode value : values) if (!value.isTextual()) throw new IllegalArgumentException("列表必须是字符串");
        }
        if (!tree.path("needsFollowUp").isBoolean()) throw new IllegalArgumentException("缺失追问标记");
        double weighted = tree.get("correctness").intValue() * .35 + tree.get("completeness").intValue() * .30
                + tree.get("principleDepth").intValue() * .20 + tree.get("expression").intValue() * .15;
        if (Math.abs(tree.get("totalScore").intValue() - weighted) > 5) {
            throw new IllegalArgumentException("总分与维度加权结果不一致");
        }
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
