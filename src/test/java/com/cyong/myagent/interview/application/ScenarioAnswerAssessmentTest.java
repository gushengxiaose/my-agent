package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScenarioAnswerAssessmentTest {
    private final ScenarioAnswerAssessment assessment = new ScenarioAnswerAssessment(new ObjectMapper());
    private final InterviewQuestion question = new InterviewQuestion(
            "resume-scenario-test", 1, ResumeScenarioQuestionGenerator.SOURCE,
            "如何保证库存预留幂等，如何补偿？", "Temporal", "中等", List.of(),
            List.of("预留幂等", "失败补偿"), "预留幂等、失败补偿",
            "保证预留幂等。流程最终失败时可撤销已确认的预留。", true);
    private final String firstPass = """
            {"principleDepth":90,"expression":90}
            """;

    @Test
    void mapsEquivalentAnswerToOriginalEvidence() throws Exception {
        var result = assessment.evaluate(firstPass, question,
                "使用唯一业务请求号。终止流程时按预留单撤销占用。",
                index -> evidence(index + 1), (index, quote) -> covered());
        assertEquals(List.of("预留幂等", "失败补偿"), result.coveredKnowledgePoints());
        assertTrue(result.missingKnowledgePoints().isEmpty());
        assertTrue(result.shortcomings().isEmpty());
        assertTrue(result.scoreReason().contains("按预留单撤销占用"));
    }

    @Test
    void keepsConfirmedOmissionsAndRejectsOutOfRangeEvidence() throws Exception {
        var result = assessment.evaluate(firstPass, question, "使用唯一业务请求号。", index ->
                evidence(index == 0 ? 1 : 0), (index, quote) -> covered());
        assertEquals(List.of("失败补偿"), result.missingKnowledgePoints());
        assertEquals(50, result.completeness());
        assertThrows(IllegalArgumentException.class, () ->
                assessment.evaluate(firstPass, question, "使用唯一业务请求号。", index ->
                        evidence(index + 1), (index, quote) -> covered()));
    }

    private String covered() { return "{\"status\":\"COVERED\"}"; }
    private String evidence(int index) { return "{\"evidenceIndex\":" + index + "}"; }
}
