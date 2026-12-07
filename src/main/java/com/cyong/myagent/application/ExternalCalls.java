package com.cyong.myagent.application;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** Queue time is part of the deadline; independent bounded pools prevent nested tool starvation. */
@Component
public class ExternalCalls {
    private final ThreadPoolExecutor models = pool("model", 4, 8);
    private final ThreadPoolExecutor vectors = pool("vector", 2, 8);
    private final ThreadLocal<ThreadPoolExecutor> current = new ThreadLocal<>();
    private final AgentRunContextHolder contexts;
    private final Duration modelTimeout;
    private final Duration vectorTimeout;
    public ExternalCalls(AgentRunContextHolder contexts,
                         @Value("${my-agent.timeouts.model:45s}") Duration modelTimeout,
                         @Value("${my-agent.timeouts.vector:15s}") Duration vectorTimeout) {
        this.contexts = contexts; this.modelTimeout = modelTimeout; this.vectorTimeout = vectorTimeout;
    }
    public <T> T model(Supplier<T> action) { return call(models, modelTimeout, action); }
    public <T> T vector(Supplier<T> action) { return call(vectors, vectorTimeout, action); }
    private <T> T call(ThreadPoolExecutor executor, Duration timeout, Supplier<T> action) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("请求已取消");
        if (current.get() == executor) return action.get(); // nested model tool uses its existing deadline
        AgentRunContext context = contexts.current();
        Future<T> future = executor.submit(() -> {
            current.set(executor);
            try { return contexts.execute(context, action); }
            finally { current.remove(); }
        });
        try { return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS); }
        catch (TimeoutException exception) {
            future.cancel(true);
            throw new DependencyUnavailableException("外部服务响应超时，请稍后重试");
        } catch (InterruptedException exception) {
            future.cancel(true); Thread.currentThread().interrupt();
            throw new CancellationException("请求已取消");
        } catch (ExecutionException exception) {
            if (exception.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new DependencyUnavailableException("外部服务暂不可用");
        } finally { if (future.isCancelled()) executor.remove((Runnable) future); }
    }
    private static ThreadPoolExecutor pool(String label, int count, int queue) {
        AtomicInteger sequence = new AtomicInteger();
        return new ThreadPoolExecutor(count, count, 0, TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(queue), task -> {
            Thread thread = new Thread(task, "my-agent-" + label + "-" + sequence.incrementAndGet());
            thread.setDaemon(true); return thread;
        }, new ThreadPoolExecutor.AbortPolicy());
    }
    @PreDestroy public void close() { models.shutdownNow(); vectors.shutdownNow(); }
}
