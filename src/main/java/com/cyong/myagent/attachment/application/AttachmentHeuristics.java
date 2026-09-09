package com.cyong.myagent.attachment.application;

import com.cyong.myagent.attachment.domain.AttachmentType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AttachmentHeuristics {

    private static final Pattern QA_BLOCK = Pattern.compile(
            "(?ims)(?:^|\\R)\\s*(?:Q|问题|题目)\\s*[:：]\\s*(.+?)\\R+\\s*(?:A|答案|回答)\\s*[:：]\\s*(.+?)(?=\\R\\s*(?:Q|问题|题目)\\s*[:：]|\\z)"
    );

    private static final Map<String, List<String>> KNOWLEDGE_ALIASES = knowledgeAliases();

    private AttachmentHeuristics() {
    }

    public static AttachmentContentAnalysis analyze(String instruction, String extractedText) {
        String prompt = safe(instruction);
        String text = safe(extractedText);
        AttachmentType type = classify(prompt, text);
        List<String> points = extractKnowledgePoints(prompt + "\n" + text);
        List<AttachmentKnowledgeCandidate> candidates = type == AttachmentType.INTERVIEW_KNOWLEDGE
                ? parseQaBlocks(text, points)
                : List.of();
        String summary = switch (type) {
            case JOB_POSTING -> "已按职位要求提取技术栈，并与现有题库进行匹配。";
            case RESUME -> "已按简历中的技能和项目经历提取可能被追问的技术点。";
            case INTERVIEW_KNOWLEDGE -> "已按面试资料识别可审核的题目和答案。";
            case UNKNOWN -> "未能明确判断资料类型，已按其中出现的技术点匹配题库。";
        };
        return new AttachmentContentAnalysis(type, summary, points, candidates);
    }

    private static AttachmentType classify(String instruction, String text) {
        String prompt = instruction.toLowerCase(Locale.ROOT);
        String content = text.toLowerCase(Locale.ROOT);
        if (containsAny(prompt, "这是我的简历", "我的简历", "个人简历", "resume", "cv")) {
            return AttachmentType.RESUME;
        }
        if (containsAny(prompt, "职位图", "职位要求", "岗位要求", "职位描述", "招聘要求", "job description", "jd")) {
            return AttachmentType.JOB_POSTING;
        }
        boolean importIntent = containsAny(prompt, "充实", "导入", "录入", "加入", "添加")
                && containsAny(prompt, "知识库", "题库", "面试题", "八股");
        if (importIntent || containsAny(prompt, "这是一份面试题", "这是一份八股", "作为知识资料")) {
            return AttachmentType.INTERVIEW_KNOWLEDGE;
        }
        if (containsAny(content, "岗位职责", "任职要求", "职位要求", "我们希望你", "薪资范围")) {
            return AttachmentType.JOB_POSTING;
        }
        if (containsAny(content, "个人简历", "教育经历", "项目经历", "工作经历", "求职意向")) {
            return AttachmentType.RESUME;
        }
        if (QA_BLOCK.matcher(text).find()
                || (count(content, "答案") >= 2 && count(content, "问题") >= 2)) {
            return AttachmentType.INTERVIEW_KNOWLEDGE;
        }
        return AttachmentType.UNKNOWN;
    }

    private static List<String> extractKnowledgePoints(String value) {
        String normalized = value.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        KNOWLEDGE_ALIASES.forEach((displayName, aliases) -> {
            if (aliases.stream().anyMatch(normalized::contains)) {
                result.add(displayName);
            }
        });
        return List.copyOf(result);
    }

    private static List<AttachmentKnowledgeCandidate> parseQaBlocks(String text, List<String> points) {
        List<AttachmentKnowledgeCandidate> result = new ArrayList<>();
        Matcher matcher = QA_BLOCK.matcher(text);
        while (matcher.find() && result.size() < 30) {
            String title = clean(matcher.group(1));
            String answer = clean(matcher.group(2));
            if (title.length() < 3 || answer.length() < 5) {
                continue;
            }
            String category = points.isEmpty() ? "用户导入" : points.get(0);
            String shortAnswer = answer.length() <= 300 ? answer : answer.substring(0, 300);
            result.add(new AttachmentKnowledgeCandidate(
                    title,
                    category,
                    "待审核",
                    points.stream().limit(5).toList(),
                    points.stream().limit(8).toList(),
                    shortAnswer,
                    answer
            ));
        }
        return List.copyOf(result);
    }

    private static Map<String, List<String>> knowledgeAliases() {
        Map<String, List<String>> aliases = new LinkedHashMap<>();
        aliases.put("Java 基础", List.of("java", "jdk", "面向对象"));
        aliases.put("Java 集合", List.of("hashmap", "concurrenthashmap", "arraylist", "linkedlist", "java 集合", "集合框架"));
        aliases.put("Java 并发", List.of("并发", "线程池", "synchronized", "volatile", "reentrantlock", "threadlocal", "juc"));
        aliases.put("JVM", List.of("jvm", "垃圾回收", "gc", "类加载", "虚拟机"));
        aliases.put("Spring", List.of("spring", "ioc", "aop", "依赖注入", "事务传播"));
        aliases.put("Spring Boot", List.of("spring boot", "springboot", "自动配置"));
        aliases.put("MySQL", List.of("mysql", "innodb", "sql", "数据库索引", "事务隔离"));
        aliases.put("Redis", List.of("redis", "缓存穿透", "缓存击穿", "缓存雪崩"));
        aliases.put("消息队列", List.of("消息队列", "rocketmq", "rabbitmq", "kafka", "mq"));
        aliases.put("微服务", List.of("微服务", "spring cloud", "注册中心", "服务治理"));
        aliases.put("分布式系统", List.of("分布式", "分布式锁", "一致性", "限流", "熔断"));
        aliases.put("设计模式", List.of("设计模式", "单例", "工厂模式", "策略模式", "观察者模式"));
        return Map.copyOf(aliases);
    }

    private static boolean containsAny(String value, String... terms) {
        for (String term : terms) {
            if (value.contains(term)) {
                return true;
            }
        }
        return false;
    }

    private static int count(String value, String term) {
        int count = 0;
        int index = 0;
        while ((index = value.indexOf(term, index)) >= 0) {
            count++;
            index += term.length();
        }
        return count;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private static String clean(String value) {
        return safe(value).replaceAll("(?m)^[-*#]+\\s*", "").trim();
    }
}
