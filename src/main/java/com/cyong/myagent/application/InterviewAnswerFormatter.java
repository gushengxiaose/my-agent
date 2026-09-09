package com.cyong.myagent.application;

import com.cyong.myagent.domain.InterviewQuestion;

/** Builds the answer contract used by both the real model and the test fallback. */
public final class InterviewAnswerFormatter {

    private InterviewAnswerFormatter() {
    }

    public static String format(InterviewQuestion question) {
        String shortAnswer = valueOrFallback(question.shortAnswer(), question.detailedAnswer());
        String detailedAnswer = valueOrFallback(question.detailedAnswer(), shortAnswer);
        String followUps = question.keywords().isEmpty()
                ? "为什么？这个方案的优缺点是什么？"
                : String.join("、", question.keywords());

        return """
                1. 核心结论
                %s

                2. 原理解释
                %s

                3. 面试回答版本
                面试中可以这样回答：%s

                4. 常见追问
                围绕以下知识点继续追问：%s
                """.formatted(shortAnswer, detailedAnswer, shortAnswer, followUps).trim();
    }

    private static String valueOrFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
