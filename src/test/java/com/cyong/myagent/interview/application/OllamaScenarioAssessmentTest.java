package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.interview.domain.EvaluationSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "ollama.scenario.live", matches = "true")
@SpringBootTest(properties = {"spring.ai.model.chat=ollama", "spring.ai.ollama.base-url=http://127.0.0.1:11434",
        "spring.ai.ollama.chat.options.model=qwen3:4b"})
class OllamaScenarioAssessmentTest {
    @Autowired InterviewAnswerEvaluator evaluator;
    @Autowired InterviewSessionService sessions;
    @Autowired QuestionRepository questions;

    @Test
    void weakAnswerSwitchesToAnOutsideBankResumeScenarioAndCompletesReport() {
        String resume = "订单系统使用 Temporal 编排库存预留与支付。我负责库存预留超时后的幂等重试，以及支付失败后的库存释放与对账。";
        var session = sessions.create("Java 后端开发", "Java 集合", "中等", 2, resume);
        var first = sessions.submitAnswer(session.id(), "我不清楚。");
        assertEquals(EvaluationSource.MODEL, first.evaluation().source());
        assertTrue(first.canContinue());

        var next = sessions.next(session.id()).currentQuestion();
        assertTrue(next.knowledgeId().startsWith("resume-scenario-"), next.toString());
        assertFalse(next.followUp());
        assertTrue(questions.findById(next.knowledgeId()).isEmpty());
        assertNotEquals(session.currentQuestion().category(), next.category());

        var result = sessions.submitAnswer(session.id(),
                "用订单号与商品号组成稳定的幂等键。数据库唯一约束防止重复预留，同一事务内保存预留结果和条件扣减库存。"
                        + "超时先核对持久状态；按固定策略限量重试，库存不足时停止。"
                        + "支付最终失败时，按预留单号撤销已确认的预留并恢复可售库存，唯一释放记录防止重复加回。");
        assertEquals(EvaluationSource.MODEL, result.evaluation().source(), result.evaluation().toString());
        assertTrue(result.completed());
        var turn = sessions.report(session.id()).turns().get(1);
        assertEquals(next.knowledgeId(), turn.knowledgeId());
        assertEquals(EvaluationSource.MODEL, turn.evaluation().source());
        System.out.printf("Ollama resume scenario [%s], score=%d%n", next.category(), turn.evaluation().totalScore());
    }

    @Test
    void distinguishesCompensationFromAnOmissionOnTheSameScenario() {
        String title = "Temporal 库存预留活动超时后可能重投。如何避免重复预留？如果支付最终失败，如何释放库存？";
        String recovery = "如果支付最终失败，我会核对已提交的预留单，按预留单号撤销占用并恢复可售数量。";
        String recoveryPoint = "支付最终失败后撤销已提交的库存预留，并恢复可用数量";
        var question = new InterviewQuestion("resume-scenario-live", 1, ResumeScenarioQuestionGenerator.SOURCE,
                title, "Temporal", "中等", List.of(),
                List.of("重复投递时复用同一订单的预留结果，避免重复扣减库存", recoveryPoint),
                "库存预留幂等、失败补偿",
                "预留活动用稳定业务键去重，预留和记录原子提交。支付最终失败后，撤销已提交的预留并恢复可用库存。", true);
        String base = "每个订单商品使用稳定的幂等键。数据库用唯一约束去重，在同一事务中扣减库存并保存预留结果；重试直接复用已有结果。";
        var covered = evaluator.evaluate(question, title, base + recovery);
        var omitted = evaluator.evaluate(question, title, base);

        assertEquals(EvaluationSource.MODEL, covered.source(), covered.toString());
        assertEquals(EvaluationSource.MODEL, omitted.source(), omitted.toString());
        assertTrue(covered.coveredKnowledgePoints().contains(recoveryPoint), covered.toString());
        assertTrue(covered.scoreReason().contains("撤销占用"), covered.toString());
        assertTrue(omitted.missingKnowledgePoints().contains(recoveryPoint), omitted.toString());
        assertTrue(covered.totalScore() > omitted.totalScore());
        System.out.printf("Ollama same-question comparison: with compensation=%d, without compensation=%d%n",
                covered.totalScore(), omitted.totalScore());
    }
}
