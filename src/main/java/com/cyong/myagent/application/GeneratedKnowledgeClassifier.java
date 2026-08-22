package com.cyong.myagent.application;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
public class GeneratedKnowledgeClassifier {

    private static final List<CategoryRule> RULES = List.of(
            new CategoryRule("Spring Boot", "spring boot", "springboot", "自动配置", "starter"),
            new CategoryRule("Java 集合", "hashmap", "arraylist", "linkedlist", "集合", "红黑树"),
            new CategoryRule("Java 并发", "线程", "并发", "synchronized", "volatile", "cas", "aqs", "threadlocal", "线程池"),
            new CategoryRule("JVM", "jvm", "垃圾回收", "gc", "类加载", "内存模型", "oom"),
            new CategoryRule("Spring", "spring", "ioc", "aop", "bean", "事务"),
            new CategoryRule("Redis", "redis", "缓存", "布隆过滤器"),
            new CategoryRule("MySQL", "mysql", "索引", "事务隔离", "mvcc", "b+树"),
            new CategoryRule("设计模式", "设计模式", "单例", "工厂模式", "观察者", "策略模式"),
            new CategoryRule("分布式系统", "分布式", "微服务", "消息队列", "限流", "熔断", "雪崩")
    );

    public String classify(String question) {
        String normalized = normalize(question);
        return RULES.stream()
                .filter(rule -> rule.matches(normalized))
                .map(CategoryRule::category)
                .findFirst()
                .orElse("Java 面试·待分类");
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private record CategoryRule(String category, List<String> terms) {
        private CategoryRule(String category, String... terms) {
            this(category, List.of(terms));
        }

        private boolean matches(String question) {
            return terms.stream().map(term -> term.toLowerCase(Locale.ROOT))
                    .anyMatch(question::contains);
        }
    }
}
