package com.cyong.myagent.interview.application;

import com.cyong.myagent.interview.domain.InterviewEvaluation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterviewFollowUpPolicyTest {

    private final InterviewEvaluation needsFollowUp = new InterviewEvaluation(
            55, 55, 45, 45, 70,
            List.of(), List.of("数组"), List.of(), List.of(),
            "回答缺少底层结构说明。", List.of("没有解释数组如何影响访问复杂度。"),
            "参考回答", true, "请解释底层结构。", List.of("question-1"));

    @Test
    void shouldAllowFollowUpUntilTheConfiguredLimit() {
        assertTrue(InterviewFollowUpPolicy.shouldAskFollowUp(needsFollowUp, 0));
        assertTrue(InterviewFollowUpPolicy.shouldAskFollowUp(needsFollowUp, 1));
        assertFalse(InterviewFollowUpPolicy.shouldAskFollowUp(needsFollowUp, 2));
    }

    @Test
    void shouldStopWhenTheAnswerDoesNotNeedFollowUp() {
        InterviewEvaluation complete = new InterviewEvaluation(
                85, 85, 85, 85, 85,
                List.of("数组"), List.of(), List.of(), List.of(),
                "关键要求已覆盖。", List.of("可以补充场景。"),
                "参考回答", false, "", List.of("question-1"));

        assertFalse(InterviewFollowUpPolicy.shouldAskFollowUp(complete, 0));
    }
}
