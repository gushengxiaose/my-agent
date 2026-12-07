package com.cyong.myagent.controller;

import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class SseTasksTest {
    @Test void boundsQueueAndShutdownInterruptsActiveRequests() throws Exception {
        var tasks = new SseTasks(Duration.ofSeconds(5));
        var started = new CountDownLatch(4);
        var interrupted = new CountDownLatch(4);
        try {
            for (int i = 0; i < 12; i++) tasks.start(emitter -> {
                started.countDown();
                try { new CountDownLatch(1).await(); }
                catch (InterruptedException error) { interrupted.countDown(); }
            });
            assertTrue(started.await(2, TimeUnit.SECONDS));
            assertThrows(RejectedExecutionException.class, () -> tasks.start(emitter -> fail()));
        } finally { tasks.close(); }
        assertTrue(interrupted.await(2, TimeUnit.SECONDS));
    }
    @Test void deadlineCancelsEvenBeforeServletInitializesEmitter() throws Exception {
        var tasks = new SseTasks(Duration.ofMillis(100));
        var interrupted = new CountDownLatch(1);
        try {
            tasks.start(emitter -> {
                try { Thread.sleep(10000); }
                catch (InterruptedException error) { interrupted.countDown(); }
            });
            assertTrue(interrupted.await(2, TimeUnit.SECONDS));
        } finally { tasks.close(); }
    }
}
