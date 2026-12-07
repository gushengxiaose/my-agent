package com.cyong.myagent.application;

import com.cyong.myagent.infrastructure.persistence.AgentRunEntity;
import com.cyong.myagent.infrastructure.persistence.AgentRunRepository;
import com.cyong.myagent.infrastructure.persistence.AgentRunStepEntity;
import com.cyong.myagent.infrastructure.persistence.AgentRunStepRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.Objects;

@Service
public class AgentRunService {

    private static final Logger log = LoggerFactory.getLogger(AgentRunService.class);

    private final AgentRunRepository runRepository;
    private final AgentRunStepRepository stepRepository;
    private final Clock clock;
    private final AgentRunMetricsReportWriter reportWriter;
    @Autowired private TransactionBoundary transactions;
    private final java.util.concurrent.atomic.AtomicBoolean metricsDirty = new java.util.concurrent.atomic.AtomicBoolean();
    private <T> T isolated(Supplier<T> action) {
        return transactions == null ? action.get() : transactions.independent(action);
    }

    @Autowired
    public AgentRunService(AgentRunRepository runRepository,
                           AgentRunStepRepository stepRepository,
                           AgentRunMetricsReportWriter reportWriter) {
        this(runRepository, stepRepository, Clock.systemUTC(), reportWriter);
    }

    public AgentRunService(AgentRunRepository runRepository,
                           AgentRunStepRepository stepRepository) {
        this(runRepository, stepRepository, Clock.systemUTC(), null);
    }

    AgentRunService(AgentRunRepository runRepository,
                    AgentRunStepRepository stepRepository,
                    Clock clock) {
        this(runRepository, stepRepository, clock, null);
    }

    AgentRunService(AgentRunRepository runRepository,
                    AgentRunStepRepository stepRepository,
                    Clock clock,
                    AgentRunMetricsReportWriter reportWriter) {
        this.runRepository = runRepository;
        this.stepRepository = stepRepository;
        this.clock = clock;
        this.reportWriter = reportWriter;
    }

    public AgentRunContext start(String conversationId, String mode, String userMessage) {
        Instant startedAt = clock.instant();
        AgentRunContext context = new AgentRunContext(
                UUID.randomUUID().toString(), conversationId, mode, startedAt
        );

        try {
            isolated(() -> runRepository.save(AgentRunEntity.running(
                    context.runId(), conversationId, mode, userMessage, startedAt
            )));
        } catch (RuntimeException exception) {
            log.warn("Agent run 写入失败，不影响本次请求: runId={}, error={}",
                    context.runId(), exception.getClass().getSimpleName());
        }
        return context;
    }

    public <T> T executeStep(AgentRunContext context,
                             String type,
                             String name,
                             Supplier<T> action) {
        if (context == null) {
            return action.get();
        }

        Instant startedAt = clock.instant();
        AgentRunStepEntity step = AgentRunStepEntity.running(
                context.runId(), context.nextStepSequence(), type, name, startedAt
        );
        try {
            step = saveStep(step);
            T result = action.get();
            Instant completedAt = clock.instant();
            step.complete(completedAt, elapsedMillis(startedAt, completedAt), summarize(result));
            saveStep(step);
            return result;
        } catch (RuntimeException exception) {
            Instant completedAt = clock.instant();
            step.fail(completedAt, elapsedMillis(startedAt, completedAt), exception.getClass().getSimpleName());
            saveStep(step);
            throw exception;
        }
    }

    public void succeed(AgentRunContext context) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override public void afterCompletion(int status) {
                            if (status == STATUS_COMMITTED) finish(context, AgentRunStatus.SUCCEEDED, null, null);
                            else finish(context, AgentRunStatus.FAILED, "BUSINESS_ROLLBACK", "业务事务未提交");
                        }
                    });
        } else finish(context, AgentRunStatus.SUCCEEDED, null, null);
    }

    public void fail(AgentRunContext context, String errorCode, String errorMessage) {
        finish(context, AgentRunStatus.FAILED, errorCode, errorMessage);
    }

    public void recordQualitySignals(AgentRunContext context,
                                     boolean groundedAnswer,
                                     boolean aiGenerated) {
        if (context == null) {
            return;
        }
        try {
            isolated(() -> {
                runRepository.findById(context.runId()).ifPresent(run -> {
                    run.recordQualitySignals(groundedAnswer, aiGenerated);
                    runRepository.save(run);
                });
                return null;
            });
        } catch (RuntimeException exception) {
            log.warn("Agent run 质量信号写入失败，不影响本次请求: runId={}, error={}",
                    context.runId(), exception.getClass().getSimpleName());
        }
    }

    public void recordFeedback(String runId, boolean helpful) {
        isolated(() -> {
            AgentRunEntity run = runRepository.findById(runId).orElseThrow(() -> new AgentRunNotFoundException(runId));
            run.recordFeedback(helpful, clock.instant());
            runRepository.save(run);
            return null;
        });
        metricsDirty.set(true);
    }

    public AgentRunMetrics metrics() {
        AgentRunMetrics metrics = calculateMetrics();
        writeReport(metrics);
        return metrics;
    }

    private AgentRunMetrics calculateMetrics() {
        var runs = runRepository.aggregateMetrics();
        var steps = stepRepository.aggregateMetrics();
        if (runs == null || steps == null) return new AgentRunMetrics(0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0);
        return new AgentRunMetrics(runs.getTotalRuns(), runs.getSucceededRuns(), runs.getFailedRuns(),
                ratio(runs.getSucceededRuns(), runs.getTotalRuns()), runs.getMeasuredRuns(), runs.getInterviewRuns(),
                runs.getGroundedInterviewRuns(), ratio(runs.getGroundedInterviewRuns(), runs.getInterviewRuns()),
                runs.getGeneratedRuns(), ratio(runs.getGeneratedRuns(), runs.getMeasuredRuns()),
                steps.getTotalTools(), steps.getSucceededTools(), ratio(steps.getSucceededTools(), steps.getTotalTools()),
                runs.getRatedRuns(), runs.getPositiveRatings(), ratio(runs.getPositiveRatings(), runs.getRatedRuns()),
                (long) runs.getAverageDuration());
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void flushMetricsSnapshot() {
        if (reportWriter == null || !metricsDirty.compareAndSet(true, false)) return;
        try { writeReport(calculateMetrics()); }
        catch (RuntimeException exception) {
            metricsDirty.set(true);
            log.warn("Metrics snapshot deferred: {}", exception.getClass().getSimpleName());
        }
    }

    private void writeReport(AgentRunMetrics metrics) {
        if (reportWriter == null) {
            return;
        }
        try {
            reportWriter.write(metrics);
        } catch (RuntimeException exception) {
            metricsDirty.set(true);
            log.warn("Agent 运行指标报告写入失败，稍后重试: error={}", exception.getClass().getSimpleName());
        }
    }

    private double ratio(long numerator, long denominator) {
        return denominator == 0 ? 0.0 : (double) numerator / denominator;
    }

    @Transactional(readOnly = true)
    public AgentRunDetail findById(String runId) {
        AgentRunEntity run = runRepository.findById(runId)
                .orElseThrow(() -> new AgentRunNotFoundException(runId));
        List<AgentRunStepDetail> steps = stepRepository.findByRunIdOrderBySequenceNoAsc(runId)
                .stream()
                .map(AgentRunStepEntity::toDetail)
                .toList();
        return run.toDetail(steps);
    }

    private AgentRunStepEntity saveStep(AgentRunStepEntity step) {
        try {
            return isolated(() -> stepRepository.save(step));
        } catch (RuntimeException exception) {
            log.warn("Agent run step 写入失败，不影响本次请求: runId={}, step={}, error={}",
                    step.getRunId(), step.getName(), exception.getClass().getSimpleName());
            return step;
        }
    }

    private void finish(AgentRunContext context,
                        AgentRunStatus status,
                        String errorCode,
                        String errorMessage) {
        if (context == null) {
            return;
        }

        try {
            isolated(() -> {
                runRepository.findById(context.runId()).ifPresent(run -> {
                    Instant completedAt = clock.instant();
                    run.finish(status, completedAt, elapsedMillis(context.startedAt(), completedAt), errorCode, errorMessage);
                    runRepository.save(run);
                });
                return null;
            });
            metricsDirty.set(true);
        } catch (RuntimeException exception) {
            log.warn("Agent run 状态更新失败，不影响本次请求: runId={}, error={}",
                    context.runId(), exception.getClass().getSimpleName());
        }
    }

    private long elapsedMillis(Instant startedAt, Instant completedAt) {
        return Math.max(0, completedAt.toEpochMilli() - startedAt.toEpochMilli());
    }

    private String summarize(Object result) {
        if (result == null) {
            return "null";
        }
        String value = String.valueOf(result).replaceAll("\\s+", " ").trim();
        return value.length() <= 500 ? value : value.substring(0, 500) + "...";
    }
}
