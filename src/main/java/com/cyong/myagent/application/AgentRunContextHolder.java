package com.cyong.myagent.application;

import org.springframework.stereotype.Component;

import java.util.function.Supplier;

@Component
public class AgentRunContextHolder {

    private final ThreadLocal<AgentRunContext> current = new ThreadLocal<>();

    public AgentRunContext current() {
        return current.get();
    }

    public <T> T execute(AgentRunContext context, Supplier<T> action) {
        AgentRunContext previous = current.get();
        if (context == null) {
            current.remove();
        } else {
            current.set(context);
        }
        try {
            return action.get();
        } finally {
            if (previous == null) {
                current.remove();
            } else {
                current.set(previous);
            }
        }
    }
}
