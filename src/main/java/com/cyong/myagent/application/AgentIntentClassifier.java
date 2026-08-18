package com.cyong.myagent.application;

import org.springframework.stereotype.Component;

@Component
public class AgentIntentClassifier {

    public AgentIntent classify(String message) {
        if (message == null || message.isBlank()) {
            return AgentIntent.UNKNOWN;
        }

        String text = message.toLowerCase();

        if (containsAny(text, "天气", "气温", "下雨", "温度")) {
            return AgentIntent.WEATHER;
        }

        if (containsAny(text, "几点", "时间", "日期", "今天", "现在")) {
            return AgentIntent.TIME;
        }

        if (containsAny(text,
                "java", "hashmap", "concurrenthashmap", "jvm",
                "spring", "redis", "mysql", "线程池", "锁",
                "volatile", "threadlocal", "面试")) {
            return AgentIntent.JAVA_INTERVIEW;
        }

        return AgentIntent.UNKNOWN;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }
}