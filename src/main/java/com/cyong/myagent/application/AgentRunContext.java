package com.cyong.myagent.application;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

public final class AgentRunContext {

    private final String runId;
    private final String conversationId;
    private final String mode;
    private final Instant startedAt;
    private final AtomicInteger nextStepSequence = new AtomicInteger(0);

    public AgentRunContext(String runId, String conversationId, String mode, Instant startedAt) {
        this.runId = runId;
        this.conversationId = conversationId;
        this.mode = mode;
        this.startedAt = startedAt;
    }

    public String runId() {
        return runId;
    }

    public String conversationId() {
        return conversationId;
    }

    public String mode() {
        return mode;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public int nextStepSequence() {
        return nextStepSequence.incrementAndGet();
    }
}
