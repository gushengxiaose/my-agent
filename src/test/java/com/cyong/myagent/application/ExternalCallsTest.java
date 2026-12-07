package com.cyong.myagent.application;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class ExternalCallsTest {
    @Test void deadlineInterruptsWorkAndPoolCanRecover() throws Exception {
        var interrupted = new CountDownLatch(1);
        var calls = new ExternalCalls(new AgentRunContextHolder(), Duration.ofMillis(100), Duration.ofMillis(100));
        try {
            assertThrows(DependencyUnavailableException.class, () -> calls.model(() -> {
                try { Thread.sleep(5000); } catch (InterruptedException error) { interrupted.countDown(); }
                return "late";
            }));
            assertTrue(interrupted.await(2, TimeUnit.SECONDS));
            assertEquals("ready", calls.model(() -> "ready"));
        } finally { calls.close(); }
    }
    @Test void nestedModelCallDoesNotDeadlockAndPropagatesContext() {
        var holder = new AgentRunContextHolder();
        var calls = new ExternalCalls(holder, Duration.ofSeconds(2), Duration.ofSeconds(2));
        var context = new AgentRunContext("id", null, "interview", java.time.Instant.now());
        try {
            assertSame(context, holder.execute(context, () -> calls.model(() -> calls.model(holder::current))));
            assertNull(holder.current());
        } finally { calls.close(); }
    }
    @Test void alreadyCancelledCallerNeverStartsExternalWork() {
        var calls = new ExternalCalls(new AgentRunContextHolder(), Duration.ofSeconds(1), Duration.ofSeconds(1));
        try {
            Thread.currentThread().interrupt();
            assertThrows(CancellationException.class, () -> calls.vector(() -> fail("Must not run")));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); calls.close(); }
    }
}
