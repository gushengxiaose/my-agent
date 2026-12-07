package com.cyong.myagent.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;

/** Writes generated runtime metrics outside the source-controlled evaluation cases. */
@Component
public class AgentRunMetricsReportWriter {

    private final Path reportPath;
    private final Clock clock;

    @Autowired
    public AgentRunMetricsReportWriter(
            @Value("${my-agent.evaluation.runtime-report-path:target/evaluation/AI_EVALUATION_RUNTIME.md}") String reportPath) {
        this(Path.of(reportPath), Clock.systemUTC());
    }

    AgentRunMetricsReportWriter(Path reportPath, Clock clock) {
        this.reportPath = reportPath;
        this.clock = clock;
    }

    public synchronized void write(AgentRunMetrics metrics) {
        if (metrics == null) return;
        Path temporaryPath = null;
        try {
            Path parent = reportPath.toAbsolutePath().getParent();
            Files.createDirectories(parent);
            temporaryPath = Files.createTempFile(parent, reportPath.getFileName() + ".", ".tmp");
            Files.writeString(temporaryPath, render(metrics), StandardCharsets.UTF_8);
            try {
                Files.move(temporaryPath, reportPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryPath, reportPath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("无法写入 Agent 运行指标报告", exception);
        } finally {
            if (temporaryPath != null) {
                try { Files.deleteIfExists(temporaryPath); } catch (IOException ignored) { }
            }
        }
    }

    private String render(AgentRunMetrics metrics) {
        Instant generatedAt = clock.instant();
        return """
                # AI Evaluation Runtime Snapshot

                本文件由 my-agent 在正常运行过程中自动生成，作为 `AI_EVALUATION.md` 的线上运行数据附录。
                它不应提交到 Git；离线评测用例和质量门禁仍维护在 `AI_EVALUATION.md`。

                - 生成时间（UTC）：%s
                - 统计范围：当前数据库中的全部 Agent 运行记录

                | 指标 | 数值 | 口径 |
                | --- | ---: | --- |
                | Agent 总运行数 | %d | `agent_runs` 中的全部运行 |
                | 成功运行数 | %d | 状态为 `SUCCEEDED` |
                | 失败运行数 | %d | 状态为 `FAILED` |
                | Agent 成功率 | %.4f | 成功运行数 / 总运行数 |
                | 已测质量信号运行数 | %d | 成功且已记录题库依据/AI 生成信号 |
                | Java 面试运行数 | %d | 成功且已记录质量信号的 interview 运行 |
                | Java 面试题库有依据率 | %.4f | 带本地引用的面试运行 / 面试运行 |
                | AI 兜底生成数 | %d | 成功且标记为 AI 生成 |
                | AI 兜底生成率 | %.4f | AI 兜底生成数 / 已测质量信号运行数 |
                | 工具步骤数 | %d | `agent_run_steps.type=tool` |
                | 成功工具步骤数 | %d | 工具步骤状态为 `SUCCEEDED` |
                | 工具成功率 | %.4f | 成功工具步骤数 / 工具步骤数 |
                | 已评价回答数 | %d | 已提交用户反馈的运行数 |
                | 有帮助回答数 | %d | `helpful=true` |
                | 用户反馈有帮助率 | %.4f | 有帮助回答数 / 已评价回答数 |
                | 平均响应耗时（ms） | %d | 有耗时记录的运行平均值 |

                ## Interpretation

                `Java 面试题库有依据率` 是可追踪性指标，不等于事实准确率。
                没有人工标注时，`用户反馈有帮助率` 表示用户主动评价为“有帮助”的比例，不能替代专家标注准确率。
                """.formatted(
                generatedAt,
                metrics.totalRuns(),
                metrics.succeededRuns(),
                metrics.failedRuns(),
                metrics.successRate(),
                metrics.measuredRuns(),
                metrics.interviewRuns(),
                metrics.groundedInterviewRate(),
                metrics.aiGeneratedRuns(),
                metrics.aiGeneratedRate(),
                metrics.toolRuns(),
                metrics.successfulToolRuns(),
                metrics.toolSuccessRate(),
                metrics.ratedRuns(),
                metrics.positiveRatings(),
                metrics.feedbackHelpfulRate(),
                metrics.averageDurationMs()
        );
    }
}
