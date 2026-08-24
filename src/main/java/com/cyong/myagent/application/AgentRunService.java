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
            runRepository.save(AgentRunEntity.running(
                    context.runId(), conversationId, mode, userMessage, startedAt
            ));
        } catch (RuntimeException exception) {
            log.warn("Agent run 写入失败，不影响本次请求: runId={}, error={}",
                    context.runId(), exception.getMessage());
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
            step.fail(completedAt, elapsedMillis(startedAt, completedAt), exception.getMessage());
            saveStep(step);
            throw exception;
        }
    }

    public void succeed(AgentRunContext context) {
        finish(context, AgentRunStatus.SUCCEEDED, null, null);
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
            runRepository.findById(context.runId()).ifPresent(run -> {
                run.recordQualitySignals(groundedAnswer, aiGenerated);
                runRepository.save(run);
            });
        } catch (RuntimeException exception) {
            log.warn("Agent run 质量信号写入失败，不影响本次请求: runId={}, error={}",
                    context.runId(), exception.getMessage());
        }
    }

    public void recordFeedback(String runId, boolean helpful) {
        AgentRunEntity run = runRepository.findById(runId)
                .orElseThrow(() -> new AgentRunNotFoundException(runId));
        run.recordFeedback(helpful, clock.instant());
        runRepository.save(run);
        writeMetricsSnapshot();
    }

    public AgentRunMetrics metrics() {
        AgentRunMetrics metrics = calculateMetrics();
        writeReport(metrics);
        return metrics;
    }

    private AgentRunMetrics calculateMetrics() {
        List<AgentRunEntity> runs = Objects.requireNonNullElse(runRepository.findAll(), List.of());
        List<AgentRunStepEntity> steps = Objects.requireNonNullElse(stepRepository.findAll(), List.of());
        long totalRuns = runs.size();
        long succeededRuns = runs.stream().filter(run -> run.getStatus() == AgentRunStatus.SUCCEEDED).count();
        long failedRuns = runs.stream().filter(run -> run.getStatus() == AgentRunStatus.FAILED).count();
        long measuredRuns = runs.stream()
                .filter(run -> run.getStatus() == AgentRunStatus.SUCCEEDED)
                .filter(run -> run.getAiGenerated() != null)
                .count();
        long toolRuns = steps.stream()
                .filter(step -> "tool".equals(step.getType()))
                .count();
        long successfulToolRuns = steps.stream()
                .filter(step -> "tool".equals(step.getType()))
                .filter(step -> step.getStatus() == AgentStepStatus.SUCCEEDED)
                .count();
        long groundedInterviewRuns = runs.stream()
                .filter(run -> "interview".equals(run.getMode()))
                .filter(run -> run.getStatus() == AgentRunStatus.SUCCEEDED)
                .filter(run -> run.getAiGenerated() != null)
                .filter(run -> Boolean.TRUE.equals(run.getGroundedAnswer()))
                .count();
        long interviewRuns = runs.stream()
                .filter(run -> "interview".equals(run.getMode()))
                .filter(run -> run.getStatus() == AgentRunStatus.SUCCEEDED)
                .filter(run -> run.getAiGenerated() != null)
                .count();
        long generatedRuns = runs.stream()
                .filter(run -> run.getStatus() == AgentRunStatus.SUCCEEDED)
                .filter(run -> Boolean.TRUE.equals(run.getAiGenerated()))
                .count();
        long ratedRuns = runs.stream().filter(run -> run.getFeedbackScore() != null).count();
        long positiveRatings = runs.stream()
                .filter(run -> Integer.valueOf(1).equals(run.getFeedbackScore()))
                .count();
        long completedWithDuration = runs.stream().filter(run -> run.getDurationMs() != null).count();
        long durationTotal = runs.stream()
                .filter(run -> run.getDurationMs() != null)
                .mapToLong(AgentRunEntity::getDurationMs)
                .sum();

        return new AgentRunMetrics(
                totalRuns,
                succeededRuns,
                failedRuns,
                ratio(succeededRuns, totalRuns),
                measuredRuns,
                interviewRuns,
                groundedInterviewRuns,
                ratio(groundedInterviewRuns, interviewRuns),
                generatedRuns,
                ratio(generatedRuns, measuredRuns),
                toolRuns,
                successfulToolRuns,
                ratio(successfulToolRuns, toolRuns),
                ratedRuns,
                positiveRatings,
                ratio(positiveRatings, ratedRuns),
                completedWithDuration == 0 ? 0 : durationTotal / completedWithDuration
        );
    }

    private void writeMetricsSnapshot() {
        if (reportWriter == null) {
            return;
        }
        try {
            writeReport(calculateMetrics());
        } catch (RuntimeException exception) {
            log.warn("Agent 运行指标报告写入失败，不影响本次请求: error={}", exception.getMessage());
        }
    }

    private void writeReport(AgentRunMetrics metrics) {
        if (reportWriter == null) {
            return;
        }
        try {
            reportWriter.write(metrics);
        } catch (RuntimeException exception) {
            log.warn("Agent 运行指标报告写入失败，不影响本次请求: error={}", exception.getMessage());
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
            return stepRepository.save(step);
        } catch (RuntimeException exception) {
            log.warn("Agent run step 写入失败，不影响本次请求: runId={}, step={}, error={}",
                    step.getRunId(), step.getName(), exception.getMessage());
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
            runRepository.findById(context.runId()).ifPresent(run -> {
                Instant completedAt = clock.instant();
                run.finish(status, completedAt,
                        elapsedMillis(context.startedAt(), completedAt), errorCode, errorMessage);
                runRepository.save(run);
                writeMetricsSnapshot();
            });
        } catch (RuntimeException exception) {
            log.warn("Agent run 状态更新失败，不影响本次请求: runId={}, error={}",
                    context.runId(), exception.getMessage());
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
