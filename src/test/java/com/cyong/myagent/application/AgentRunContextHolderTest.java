package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AgentRunContextHolderTest {

    @Test
    void shouldExposeContextOnlyDuringExecutionAndRestorePreviousContext() {
        AgentRunContextHolder holder = new AgentRunContextHolder();
        AgentRunContext outer = new AgentRunContext("outer", "conversation-1", "general", Instant.now());
        AgentRunContext inner = new AgentRunContext("inner", "conversation-1", "general", Instant.now());

        assertNull(holder.current());
        holder.execute(outer, () -> {
            assertEquals("outer", holder.current().runId());
            holder.execute(inner, () -> {
                assertEquals("inner", holder.current().runId());
                return null;
            });
            assertEquals("outer", holder.current().runId());
            return null;
        });
        assertNull(holder.current());
    }
}
