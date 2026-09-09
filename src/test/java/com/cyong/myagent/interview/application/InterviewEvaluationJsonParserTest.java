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
                  "needsFollowUp": false,
                  "recommendedFollowUpQuestion": "",
                  "references": ["other-question"]
                }
                """, question, "HashMap 使用数组。");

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
}
