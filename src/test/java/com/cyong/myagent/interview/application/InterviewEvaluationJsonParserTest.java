package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterviewEvaluationJsonParserTest {

    @Test
    void shouldKeepOnlyCurrentQuestionAsReference() {
        InterviewQuestion question = new InterviewQuestion(
                "java-basic-1", 1, "java-basic", "HashMap", "Java 集合", "中等",
                List.of("集合"), List.of("数组"), "短答案", "详细答案");
        InterviewEvaluationJsonParser parser = new InterviewEvaluationJsonParser(new ObjectMapper());

        InterviewEvaluation result = parser.parseOrFallback("""
                {
                  "totalScore": 80,
                  "correctness": 80,
                  "completeness": 80,
                  "principleDepth": 80,
                  "expression": 80,
                  "coveredKnowledgePoints": ["数组"],
                  "missingKnowledgePoints": [],
                  "misconceptions": [],
                  "suggestions": [],
                  "scoreReason": "MODEL_EXPLANATION",
                  "shortcomings": [],
                  "recommendedAnswer": "参考答案",
                  "needsFollowUp": false,
                  "recommendedFollowUpQuestion": "",
                  "references": ["other-question"]
                }
                """, question, "HashMap 使用数组。");

        assertEquals("MODEL_EXPLANATION", result.scoreReason());
        assertEquals(com.cyong.myagent.interview.domain.EvaluationSource.MODEL, result.source());
        assertEquals(List.of(question.id()), result.references());
    }

    @Test
    void shouldParseExplanationsAndReferenceAnswer() {
        InterviewQuestion question = new InterviewQuestion(
                "java-basic-2", 2, "java-basic", "ArrayList 和 LinkedList", "Java 集合", "中等",
                List.of("集合"), List.of("ArrayList", "LinkedList"), "短答案", "详细答案");
        InterviewEvaluationJsonParser parser = new InterviewEvaluationJsonParser(new ObjectMapper());

        InterviewEvaluation result = parser.parseOrFallback("""
                {
                  "totalScore": 84,
                  "correctness": 88,
                  "completeness": 80,
                  "principleDepth": 82,
                  "expression": 86,
                  "coveredKnowledgePoints": ["数组"],
                  "missingKnowledgePoints": ["双向链表"],
                  "misconceptions": [],
                  "suggestions": ["补充定位节点的成本"],
                  "scoreReason": "说明了数组访问，但没有解释链表定位。",
                  "shortcomings": ["没有说明 LinkedList 定位节点通常需要遍历。"],
                  "recommendedAnswer": "ArrayList 基于动态数组，LinkedList 基于双向链表。",
                  "needsFollowUp": true,
                  "recommendedFollowUpQuestion": "请解释定位节点的复杂度。",
                  "references": ["java-basic-2"]
                }
                """, question, "ArrayList 和 LinkedList 的区别？", "ArrayList 基于数组。");

        assertEquals("说明了数组访问，但没有解释链表定位。", result.scoreReason());
        assertEquals(List.of("没有说明 LinkedList 定位节点通常需要遍历。"), result.shortcomings());
        assertEquals("ArrayList 基于动态数组，LinkedList 基于双向链表。", result.recommendedAnswer());
        assertTrue(result.needsFollowUp());
    }

    @Test
    void shouldFallbackWhenExplanationFieldsAreMissing() {
        InterviewQuestion question = new InterviewQuestion(
                "java-basic-3", 3, "java-basic", "HashMap", "Java 集合", "中等",
                List.of("集合"), List.of("HashMap", "数组"), "短答案", "详细答案");
        InterviewEvaluationJsonParser parser = new InterviewEvaluationJsonParser(new ObjectMapper());

        InterviewEvaluation result = parser.parseOrFallback("""
                {
                  "totalScore": 80,
                  "correctness": 80,
                  "completeness": 80,
                  "principleDepth": 80,
                  "expression": 80,
                  "coveredKnowledgePoints": ["数组"],
                  "missingKnowledgePoints": [],
                  "misconceptions": [],
                  "suggestions": [],
                  "needsFollowUp": false,
                  "recommendedFollowUpQuestion": "",
                  "references": []
                }
                """, question, "HashMap", "HashMap 使用数组。");

        assertFalse(result.scoreReason().isBlank());
        assertFalse(result.shortcomings().isEmpty());
        assertFalse(result.recommendedAnswer().isBlank());
    }
    @Test
    void rejectsInvalidRawScoresAndAcceptsPerfectAnswerWithoutShortcomings() throws Exception {
        var mapper = new ObjectMapper();
        var parser = new InterviewEvaluationJsonParser(mapper);
        var question = new InterviewQuestion(1, "HashMap", "Java", "中等", List.of("HashMap"), List.of("数组"), "答案", "详细答案");
        var valid = mapper.createObjectNode();
        for (String name : List.of("totalScore", "correctness", "completeness", "principleDepth", "expression")) valid.put(name, 95);
        for (String name : List.of("coveredKnowledgePoints", "missingKnowledgePoints", "misconceptions", "suggestions", "shortcomings", "references")) valid.putArray(name);
        valid.put("scoreReason", "完整正确").put("recommendedAnswer", "参考答案").put("needsFollowUp", false);
        assertEquals(com.cyong.myagent.interview.domain.EvaluationSource.MODEL,
                parser.parseOrFallback(valid.toString(), question, "回答").source());
        for (int score : new int[]{-1, 101, 999}) {
            var invalid = valid.deepCopy(); invalid.put("totalScore", score);
            var result = parser.parseOrFallback(invalid.toString(), question, "回答");
            assertEquals(com.cyong.myagent.interview.domain.EvaluationSource.FALLBACK, result.source());
            assertFalse(result.updatesLearningState());
        }
        var missing = valid.deepCopy(); missing.remove("correctness");
        assertFalse(parser.parseOrFallback(missing.toString(), question, "回答").updatesLearningState());
        var coerced = valid.deepCopy(); coerced.put("correctness", "95");
        assertFalse(parser.parseOrFallback(coerced.toString(), question, "回答").updatesLearningState());
        var inconsistent = valid.deepCopy(); inconsistent.put("totalScore", 10);
        assertFalse(parser.parseOrFallback(inconsistent.toString(), question, "回答").updatesLearningState());
    }
}
