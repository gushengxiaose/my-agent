package com.cyong.myagent.interview.application;

import org.springframework.ai.ollama.api.OllamaChatOptions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class OllamaInterviewOptions {
    private static final Map<String, Object> TEXT = Map.of("type", "string");
    private static final Map<String, Object> REQUIRED_TEXT = Map.of("type", "string", "minLength", 1);
    private static final Map<String, Object> TEXT_LIST = Map.of("type", "array", "items", TEXT);

    private OllamaInterviewOptions() {}

    static OllamaChatOptions evaluation() {
        var fields = new LinkedHashMap<String, Object>();
        for (String name : List.of("correctness", "completeness", "principleDepth", "expression", "totalScore")) {
            fields.put(name, Map.of("type", "integer", "minimum", 0, "maximum", 100));
        }
        for (String name : List.of("coveredKnowledgePoints", "missingKnowledgePoints", "misconceptions",
                "suggestions", "shortcomings", "references")) {
            fields.put(name, TEXT_LIST);
        }
        fields.put("scoreReason", REQUIRED_TEXT);
        fields.put("recommendedAnswer", REQUIRED_TEXT);
        fields.put("needsFollowUp", Map.of("type", "boolean"));
        fields.put("recommendedFollowUpQuestion", TEXT);
        return structured(fields);
    }

    static OllamaChatOptions scenario() {
        var fields = new LinkedHashMap<String, Object>();
        fields.put("resumeEvidence", TEXT);
        fields.put("topic", TEXT);
        fields.put("question", TEXT);
        fields.put("keyPoints", TEXT_LIST);
        fields.put("rubric", TEXT);
        return structured(fields);
    }

    static OllamaChatOptions scenarioEvidence(int excerptCount) {
        return structured(Map.of("evidenceIndex", Map.of("type", "integer", "minimum", 0, "maximum", excerptCount)));
    }

    static OllamaChatOptions scenarioJudgement() {
        var checkFields = new LinkedHashMap<String, Object>();
        checkFields.put("reason", REQUIRED_TEXT);
        checkFields.put("status", Map.of("type", "string", "enum", List.of("MISSING", "INCORRECT", "PARTIAL", "COVERED")));
        return structured(checkFields);
    }

    static OllamaChatOptions scenarioDimensions() {
        var score = Map.of("type", "integer", "minimum", 0, "maximum", 100);
        return structured(Map.of("principleDepth", score, "expression", score));
    }

    private static OllamaChatOptions structured(Map<String, Object> fields) {
        return OllamaChatOptions.builder().format(schema(fields)).disableThinking().temperature(0.0).build();
    }

    private static Map<String, Object> schema(Map<String, Object> fields) {
        return Map.of("type", "object", "properties", fields,
                "required", List.copyOf(fields.keySet()), "additionalProperties", false);
    }
}
