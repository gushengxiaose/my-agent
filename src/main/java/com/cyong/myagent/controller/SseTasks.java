package com.cyong.myagent.controller;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.function.Consumer;

@Component
public class SseTasks {
    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(4,4,0,TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(8), task -> {
                Thread thread = new Thread(task,"my-agent-stream"); thread.setDaemon(true); return thread;
            }, new ThreadPoolExecutor.AbortPolicy());
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task,"my-agent-stream-deadline"); thread.setDaemon(true); return thread;
    });
    private final long timeoutMs;
    public SseTasks(@Value("${my-agent.timeouts.stream:120s}") Duration timeout) { timeoutMs = timeout.toMillis(); }
    public SseEmitter start(Consumer<SseEmitter> action) {
        SseEmitter emitter = new SseEmitter(timeoutMs);
        var deadlineRef = new java.util.concurrent.atomic.AtomicReference<ScheduledFuture<?>>();
        FutureTask<Void> task = new FutureTask<>(() -> {
            try { action.accept(emitter); return null; }
            finally { var deadline = deadlineRef.get(); if (deadline != null) deadline.cancel(false); }
        });
        Runnable cancel = () -> { task.cancel(true); workers.remove(task); };
        ScheduledFuture<?> deadline = timer.schedule(() -> {
            cancel.run();
            emitter.completeWithError(new org.springframework.web.context.request.async.AsyncRequestTimeoutException());
        }, timeoutMs, TimeUnit.MILLISECONDS);
        deadlineRef.set(deadline);
        emitter.onCompletion(() -> { deadline.cancel(false); if (!task.isDone()) cancel.run(); });
        emitter.onTimeout(() -> { cancel.run(); deadline.cancel(false); emitter.complete(); });
        emitter.onError(error -> { cancel.run(); deadline.cancel(false); });
        try { workers.execute(task); }
        catch (RejectedExecutionException rejected) { deadline.cancel(false); task.cancel(false); throw rejected; }
        return emitter;
    }
    @PreDestroy public void close() { workers.shutdownNow(); timer.shutdownNow(); }
}
