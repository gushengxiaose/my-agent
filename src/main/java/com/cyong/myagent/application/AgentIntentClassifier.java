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

        // Do not treat standalone "今天" or "现在" as a time request. They
        // commonly appear in advice such as "今天的学习计划" or "现在请从
        // 技术人员的角度评价". Require an explicit clock/date expression.
        if (containsAny(text, "几点", "几点钟", "当前时间", "现在时间", "本地时间",
                "什么时间", "当前日期", "今天日期", "今天几号", "什么日期", "日期是什么")) {
            return AgentIntent.TIME;
        }

        // Meta feedback about the assistant should remain model conversation,
        // even when it mentions the word "面试".
        if (containsAny(text, "建议", "意见", "评价", "专业")
                && !containsAny(text, "java", "hashmap", "jvm", "spring", "redis", "mysql",
                "线程池", "volatile", "threadlocal", "锁", "并发", "数据库")) {
            return AgentIntent.UNKNOWN;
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
