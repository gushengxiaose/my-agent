package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Component
@Lazy
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "dashscope")
public class SpringAiInterviewAnswerEvaluator implements InterviewAnswerEvaluator {

    private final ChatClient chatClient;
    private final InterviewEvaluationJsonParser parser;

    public SpringAiInterviewAnswerEvaluator(ChatClient.Builder chatClientBuilder,
                                            InterviewEvaluationJsonParser parser) {
        this.chatClient = chatClientBuilder.build();
        this.parser = parser;
    }

    @Override
    public InterviewEvaluation evaluate(InterviewQuestion question, String askedQuestion, String userAnswer) {
        String prompt = """
                你是 Java 面试官。只能根据给定的题库标准答案评价候选人的回答。
                必须只输出一个 JSON 对象，不要 Markdown，不要额外解释。
                JSON 字段必须是：totalScore, correctness, completeness, principleDepth,
                expression, coveredKnowledgePoints, missingKnowledgePoints, misconceptions,
                suggestions, scoreReason, shortcomings, recommendedAnswer, needsFollowUp,
                recommendedFollowUpQuestion, references。
                五个分数字段都是 0 到 100 的整数；列表字段都是字符串数组；references 只能填写题目的 knowledgeId。
                scoreReason 必须说明本轮各维度为什么得到这些分数，并引用候选人回答中的具体证据。
                shortcomings 必须逐条指出本轮回答实际缺少、错误或没有展开的内容，不能只重复知识点名称。
                recommendedAnswer 必须给出一段可以直接用于面试的完整参考回答，只能依据标准答案组织。
                如果当前是追问，只评价候选人对“本轮问题”的回答，不要因为原题还有其他未涉及知识点而扣分。
                如果回答为空或明显错误，应降低分数并列出具体不足。

                题目：%s
                本轮问题：%s
                分类：%s
                难度：%s
                关键词：%s
                标准短答案：%s
                标准详细答案：%s
                候选人回答：%s
                """.formatted(question.title(), askedQuestion, question.category(), question.difficult(),
                String.join(", ", question.keywords()), question.shortAnswer(),
                question.detailedAnswer(), userAnswer == null ? "" : userAnswer);
        String raw = chatClient.prompt().user(prompt).call().content();
        return parser.parseOrFallback(raw, question, askedQuestion, userAnswer);
    }
}
