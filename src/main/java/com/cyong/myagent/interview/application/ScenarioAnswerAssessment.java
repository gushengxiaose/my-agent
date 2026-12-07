package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.interview.domain.EvaluationSource;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.BiFunction;

final class ScenarioAnswerAssessment {
    private final ObjectMapper mapper;

    ScenarioAnswerAssessment(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    InterviewEvaluation evaluate(String raw, InterviewQuestion question, String answer,
                                 IntFunction<String> locateEvidence,
                                 BiFunction<Integer, String, String> assessEvidence) throws JsonProcessingException {
        var assessment = read(raw, Assessment.class);
        if (assessment == null || !validScore(assessment.expression()) || !validScore(assessment.principleDepth())) {
            throw new IllegalArgumentException("场景题评分格式不完整");
        }
        var points = question.keywords();
        if (points.isEmpty()) throw new IllegalArgumentException("场景题缺少评分考点");
        var excerpts = excerpts(answer);

        var covered = new ArrayList<String>();
        var missing = new ArrayList<String>();
        var errors = new ArrayList<String>();
        var shortcomings = new ArrayList<String>();
        var evidence = new ArrayList<String>();
        double correctness = 0;
        double completeness = 0;
        for (int index = 0; index < points.size(); index++) {
            String point = points.get(index);
            Evidence location = read(locateEvidence.apply(index), Evidence.class);
            if (location == null || location.evidenceIndex() == null
                    || location.evidenceIndex() < 0 || location.evidenceIndex() > excerpts.size()) {
                throw new IllegalArgumentException("证据编号必须指向回答原文");
            }
            String quote = location.evidenceIndex() == 0 ? "" : excerpts.get(location.evidenceIndex() - 1);
            Check check = quote.isEmpty() ? new Check(null, Status.MISSING)
                    : read(assessEvidence.apply(index, quote), Check.class);
            if (check == null || check.status() == null) throw new IllegalArgumentException("缺少考点评价");
            switch (check.status()) {
                case COVERED -> {
                    covered.add(point);
                    evidence.add(point + "已覆盖（「" + quote + "」）");
                    correctness += 1;
                    completeness += 1;
                }
                case PARTIAL -> {
                    shortcomings.add("「" + point + "」已提及，可进一步说明（「" + quote + "」）。"
                            + (check.reason() == null ? "" : check.reason()));
                    correctness += 1;
                    completeness += 0.5;
                }
                case INCORRECT -> errors.add("「" + point + "」的处理方式需要纠正（「" + quote + "」）。"
                        + (check.reason() == null ? "" : check.reason()));
                case MISSING -> {
                    missing.add(point);
                    shortcomings.add("未说明「" + point + "」。");
                }
            }
        }

        int correctScore = percent(correctness, points.size());
        int completeScore = percent(completeness, points.size());
        int depthScore = Math.min(assessment.principleDepth(), correctScore);
        int expression = assessment.expression();
        int total = InterviewEvaluationSupport.weighted(correctScore, completeScore, depthScore, expression);
        String reason = "按本题考点和回答原文评分。"
                + (evidence.isEmpty() ? "" : String.join("；", evidence) + "。");
        return new InterviewEvaluation(total, correctScore, completeScore, depthScore, expression,
                covered, missing, errors, List.of(), reason, shortcomings, question.detailedAnswer(),
                false, "", List.of(), EvaluationSource.MODEL, "");
    }

    private <T> T read(String raw, Class<T> type) throws JsonProcessingException {
        if (raw == null) throw new IllegalArgumentException("场景题评分为空");
        String json = raw.strip();
        if (json.startsWith("```") && json.endsWith("```") && json.indexOf('\n') >= 0) {
            json = json.substring(json.indexOf('\n') + 1, json.length() - 3).strip();
        }
        return mapper.readerFor(type)
                .without(com.fasterxml.jackson.databind.DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .readValue(json);
    }

    static List<String> excerpts(String answer) {
        return java.util.Arrays.stream(answer.split("(?<=[。！？；!?;])|\\R"))
                .map(String::strip).filter(text -> !text.isEmpty()).toList();
    }

    private static boolean validScore(Integer score) {
        return score != null && score >= 0 && score <= 100;
    }

    private static int percent(double points, int size) {
        return (int) Math.round(points * 100 / size);
    }

    enum Status { COVERED, PARTIAL, INCORRECT, MISSING }

    record Evidence(Integer evidenceIndex) {}
    record Check(String reason, Status status) {}

    record Assessment(Integer principleDepth, Integer expression) {}
}
