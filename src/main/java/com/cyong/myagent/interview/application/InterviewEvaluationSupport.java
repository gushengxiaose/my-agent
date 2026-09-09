package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.InterviewEvaluation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class InterviewEvaluationSupport {

    private InterviewEvaluationSupport() {
    }

    static InterviewEvaluation deterministic(InterviewQuestion question, String userAnswer) {
        return deterministic(question, question == null ? "" : question.title(), userAnswer);
    }

    static InterviewEvaluation deterministic(InterviewQuestion question,
                                              String askedQuestion,
                                              String userAnswer) {
        String answer = normalize(userAnswer);
        List<String> knowledgePoints = focusKnowledgePoints(question, askedQuestion);
        List<String> covered = knowledgePoints.stream()
                .filter(point -> contains(answer, point))
                .toList();
        List<String> missing = knowledgePoints.stream()
                .filter(point -> !covered.contains(point))
                .toList();

        int coverage = knowledgePoints.isEmpty()
                ? answer.isBlank() ? 0 : 70
                : (int) Math.round(covered.size() * 100.0 / knowledgePoints.size());
        int correctness = answer.isBlank() ? 0 : Math.min(100, coverage + (answer.length() >= 30 ? 10 : 0));
        int completeness = Math.min(100, coverage);
        int depth = answer.isBlank() ? 0 : Math.min(100,
                coverage / 2 + (answer.length() >= 80 ? 35 : answer.length() >= 40 ? 20 : 5));
        int expression = answer.isBlank() ? 0 : answer.length() >= 20 ? 85 : 60;
        int total = weighted(correctness, completeness, depth, expression);

        List<String> suggestions = new ArrayList<>();
        if (!missing.isEmpty()) {
            suggestions.add("补充知识点：" + String.join("、", missing));
        }
        if (depth < 70) {
            suggestions.add("补充底层原理、适用边界和实际场景，避免只背结论。");
        }
        if (expression < 70) {
            suggestions.add("用“结论 - 原理 - 场景 - 注意事项”的顺序组织面试回答。");
        }

        String scoreReason = scoreReason(total, correctness, completeness, depth, expression,
                covered, missing);
        List<String> shortcomings = shortcomings(answer, question, askedQuestion, missing,
                correctness, completeness, depth, expression);
        String recommendedAnswer = recommendedAnswer(question, askedQuestion);

        boolean followUp = !answer.isBlank() && (!missing.isEmpty() || total < 75);
        String followUpQuestion = followUp && !missing.isEmpty()
                ? "请进一步解释“" + missing.get(0) + "”的原理，并说明它在 Java 后端中的使用场景。"
                : followUp ? "请结合一个实际场景，进一步说明这道题的底层原理和边界条件。" : "";
        return new InterviewEvaluation(total, correctness, completeness, depth, expression,
                covered, missing, List.of(), suggestions, scoreReason, shortcomings,
                recommendedAnswer, followUp, followUpQuestion,
                List.of(question.id()));
    }

    static List<String> focusKnowledgePoints(InterviewQuestion question, String askedQuestion) {
        if (question == null) {
            return List.of();
        }
        List<String> allPoints = knowledgePoints(question);
        String asked = normalize(askedQuestion);
        String title = normalize(question.title());
        if (asked.isBlank() || asked.equals(title) || asked.contains(title)) {
            return allPoints;
        }

        LinkedHashSet<String> focused = new LinkedHashSet<>(allPoints.stream()
                .filter(point -> contains(asked, point))
                .toList());
        String standard = normalize(question.shortAnswer() + " " + question.detailedAnswer());
        if (contains(asked, "数据结构") || contains(asked, "底层结构")) {
            addIfPresent(focused, standard, "数组");
            addIfPresent(focused, standard, "链表");
            addIfPresent(focused, standard, "双向链表");
            addIfPresent(focused, standard, "红黑树");
        }
        if (contains(asked, "复杂度")) {
            addIfPresent(focused, standard, "o(1)");
            addIfPresent(focused, standard, "o(n)");
            addIfPresent(focused, standard, "o(log n)");
            addIfPresent(focused, standard, "随机访问");
            addIfPresent(focused, standard, "遍历");
        }
        if (contains(asked, "插入") || contains(asked, "增删") || contains(asked, "删除")) {
            addIfPresent(focused, standard, "插入");
            addIfPresent(focused, standard, "删除");
            addIfPresent(focused, standard, "移动后续元素");
            addIfPresent(focused, standard, "修改指针");
        }
        if (contains(asked, "访问") || contains(asked, "查找") || contains(asked, "查询")) {
            addIfPresent(focused, standard, "随机访问");
            addIfPresent(focused, standard, "遍历");
        }
        // A generic follow-up evaluates the answer's explanation quality. It
        // must not silently reopen every keyword from the original question.
        return List.copyOf(focused);
    }

    private static void addIfPresent(Set<String> points, String standard, String point) {
        if (standard.contains(normalize(point))) {
            points.add(point);
        }
    }

    private static String scoreReason(int total, int correctness, int completeness,
                                      int depth, int expression,
                                      List<String> covered, List<String> missing) {
        StringBuilder reason = new StringBuilder()
                .append("本轮总分为 ").append(total)
                .append("，按正确性 35%、完整性 30%、原理深度 20%、面试表达 15% 加权。")
                .append("正确性 ").append(correctness)
                .append(" 分，完整性 ").append(completeness)
                .append(" 分，原理深度 ").append(depth)
                .append(" 分，面试表达 ").append(expression).append(" 分。");
        if (!covered.isEmpty()) {
            reason.append("回答中识别到：").append(String.join("、", covered)).append("。");
        }
        if (!missing.isEmpty()) {
            reason.append("由于没有充分说明：").append(String.join("、", missing))
                    .append("，完整性和原理深度被扣分。");
        } else if (depth < 70) {
            reason.append("知识点基本覆盖，但原理、因果关系或边界条件说明不够，因此原理深度被扣分。");
        }
        return reason.toString();
    }

    private static List<String> shortcomings(String answer, InterviewQuestion question,
                                              String askedQuestion, List<String> missing,
                                              int correctness, int completeness,
                                              int depth, int expression) {
        List<String> result = new ArrayList<>();
        if (answer.isBlank()) {
            result.add("本轮没有提供可评估的技术内容，因此四个维度均无法得分。");
            return result;
        }
        if (!missing.isEmpty()) {
            result.add("本轮问题要求说明“" + String.join("、", missing)
                    + "”，回答没有明确提到或解释这些内容，导致完整性只有 "
                    + completeness + " 分。");
        }
        if (depth < 70) {
            result.add("回答主要给出了结论或复杂度，没有把“底层数据结构如何导致复杂度差异”讲成因果关系，原理深度只有 "
                    + depth + " 分。");
        }
        if (correctness < 70) {
            result.add("回答与题库标准答案的关键结论对应不完整，正确性只有 " + correctness + " 分；建议逐项回应题目中的要求。");
        }
        if (expression < 70) {
            result.add("回答信息密度或组织结构不足，建议按结论、原理、复杂度、场景的顺序表达。");
        }
        if (result.isEmpty()) {
            result.add("没有发现明显的知识性缺陷，可以继续补充边界条件和实际场景，让回答更接近高级面试表达。");
        }
        return result;
    }

    private static String recommendedAnswer(InterviewQuestion question, String askedQuestion) {
        String shortAnswer = question.shortAnswer() == null ? "" : question.shortAnswer().trim();
        String detailedAnswer = question.detailedAnswer() == null ? "" : question.detailedAnswer().trim();
        if (shortAnswer.isBlank()) {
            return detailedAnswer;
        }
        if (detailedAnswer.isBlank()) {
            return shortAnswer;
        }
        String fullAnswer = shortAnswer + "\n" + detailedAnswer;
        String title = normalize(question.title());
        String asked = normalize(askedQuestion);
        if (asked.isBlank() || asked.equals(title) || asked.contains(title)) {
            return fullAnswer;
        }
        List<String> focus = focusKnowledgePoints(question, askedQuestion);
        String focusedAnswer = java.util.Arrays.stream(fullAnswer.split("(?<=[。；.!?])\\s*|\\R"))
                .map(String::trim)
                .filter(sentence -> !sentence.isBlank())
                .filter(sentence -> focus.stream().anyMatch(point -> contains(sentence, point)))
                .distinct()
                .reduce((left, right) -> left + " " + right)
                .orElse("");
        return focusedAnswer.isBlank() ? fullAnswer : focusedAnswer;
    }

    static List<String> knowledgePoints(InterviewQuestion question) {
        Set<String> points = new LinkedHashSet<>();
        points.addAll(question.keywords());
        points.addAll(question.tags());
        if (points.isEmpty() && question.category() != null) {
            points.add(question.category());
        }
        return points.stream()
                .filter(point -> point != null && normalize(point).length() >= 2)
                .map(String::trim)
                .distinct()
                .toList();
    }

    static boolean contains(String answer, String point) {
        String normalizedPoint = normalize(point);
        if (normalizedPoint.isBlank()) {
            return false;
        }
        return answer.contains(normalizedPoint);
    }

    static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", "")
                .replace("`", "");
    }

    static int weighted(int correctness, int completeness, int depth, int expression) {
        return (int) Math.round(correctness * 0.35
                + completeness * 0.30
                + depth * 0.20
                + expression * 0.15);
    }
}
