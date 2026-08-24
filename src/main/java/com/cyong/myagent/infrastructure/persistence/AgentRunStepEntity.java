package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.application.AgentRunStepDetail;
import com.cyong.myagent.application.AgentStepStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "agent_run_steps")
public class AgentRunStepEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", length = 36, nullable = false)
    private String runId;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Column(nullable = false, length = 32)
    private String type;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AgentStepStatus status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "output_summary", columnDefinition = "LONGTEXT")
    private String outputSummary;

    @Column(name = "error_message", columnDefinition = "LONGTEXT")
    private String errorMessage;

    protected AgentRunStepEntity() {
    }

    public static AgentRunStepEntity running(String runId,
                                              int sequenceNo,
                                              String type,
                                              String name,
                                              Instant startedAt) {
        AgentRunStepEntity entity = new AgentRunStepEntity();
        entity.runId = runId;
        entity.sequenceNo = sequenceNo;
        entity.type = type;
        entity.name = name;
        entity.status = AgentStepStatus.RUNNING;
        entity.startedAt = startedAt;
        return entity;
    }

    public void complete(Instant completedAt, long durationMs, String outputSummary) {
        this.status = AgentStepStatus.SUCCEEDED;
        this.completedAt = completedAt;
        this.durationMs = durationMs;
        this.outputSummary = outputSummary;
    }

    public void fail(Instant completedAt, long durationMs, String errorMessage) {
        this.status = AgentStepStatus.FAILED;
        this.completedAt = completedAt;
        this.durationMs = durationMs;
        this.errorMessage = errorMessage;
    }

    public AgentRunStepDetail toDetail() {
        return new AgentRunStepDetail(
                id,
                sequenceNo,
                type,
                name,
                status,
                startedAt,
                completedAt,
                durationMs,
                outputSummary,
                errorMessage
        );
    }

    public String getRunId() {
        return runId;
    }

    public String getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public AgentStepStatus getStatus() {
        return status;
    }
}
