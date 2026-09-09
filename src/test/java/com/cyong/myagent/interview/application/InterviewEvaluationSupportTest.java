package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterviewEvaluationSupportTest {

    @Test
    void shouldEvaluateOnlyTheKnowledgePointsMentionedByTheFollowUp() {
        InterviewQuestion question = new InterviewQuestion(
                "java-collection-1", 1, "java-collection", "Java 集合", "Java 集合", "中等",
                List.of("集合"),
                List.of("ArrayList", "LinkedList", "HashMap", "TreeMap", "ConcurrentHashMap"),
                "短答案",
                "ArrayList 基于动态数组，LinkedList 基于双向链表。随机访问通常是 O(1)，定位节点需要遍历，"
                        + "中间插入或删除需要移动后续元素或修改指针。HashMap、TreeMap 和 ConcurrentHashMap 用于其他场景。 ");

        String followUp = "请解释 ArrayList 和 LinkedList 在增删查操作上的时间复杂度，"
                + "并说明其底层数据结构如何导致这些差异？";
        InterviewEvaluation result = InterviewEvaluationSupport.deterministic(
                question, followUp, "ArrayList 基于数组，随机访问 O(1)。LinkedList 基于双向链表。");

        assertTrue(result.coveredKnowledgePoints().contains("ArrayList"));
        assertTrue(result.coveredKnowledgePoints().contains("LinkedList"));
        assertFalse(result.missingKnowledgePoints().contains("HashMap"));
        assertFalse(result.missingKnowledgePoints().contains("TreeMap"));
        assertFalse(result.missingKnowledgePoints().contains("ConcurrentHashMap"));
    }
}
