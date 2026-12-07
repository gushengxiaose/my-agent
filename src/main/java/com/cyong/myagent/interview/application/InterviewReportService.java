package com.cyong.myagent.interview.application;

import com.cyong.myagent.infrastructure.persistence.InterviewKnowledgeMasteryEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewReportEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewReportJpaRepository;
import com.cyong.myagent.infrastructure.persistence.InterviewSessionEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewTurnEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewKnowledgeMasteryJpaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class InterviewReportService {

    private final InterviewReportJpaRepository reportRepository;
    private final InterviewKnowledgeMasteryJpaRepository masteryRepository;
    private final InterviewJsonCodec jsonCodec;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public InterviewReportService(InterviewReportJpaRepository reportRepository,
                                  InterviewKnowledgeMasteryJpaRepository masteryRepository,
                                  InterviewJsonCodec jsonCodec) {
        this(reportRepository, masteryRepository, jsonCodec, new ObjectMapper(), Clock.systemUTC());
    }

    @Autowired
    public InterviewReportService(InterviewReportJpaRepository reportRepository,
                                  InterviewKnowledgeMasteryJpaRepository masteryRepository,
                                  InterviewJsonCodec jsonCodec,
                                  ObjectMapper objectMapper) {
        this(reportRepository, masteryRepository, jsonCodec, objectMapper, Clock.systemUTC());
    }

    InterviewReportService(InterviewReportJpaRepository reportRepository,
                           InterviewKnowledgeMasteryJpaRepository masteryRepository,
                           InterviewJsonCodec jsonCodec, Clock clock) {
        this(reportRepository, masteryRepository, jsonCodec, new ObjectMapper(), clock);
    }

    InterviewReportService(InterviewReportJpaRepository reportRepository,
                           InterviewKnowledgeMasteryJpaRepository masteryRepository,
                           InterviewJsonCodec jsonCodec,
                           ObjectMapper objectMapper,
                           Clock clock) {
        this.reportRepository = reportRepository;
        this.masteryRepository = masteryRepository;
        this.jsonCodec = jsonCodec;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public InterviewReport generate(InterviewSessionEntity session, List<InterviewTurnEntity> turnEntities) {
        Instant createdAt = clock.instant();
        List<InterviewTurnView> turns = turnEntities.stream()
                .map(turn -> InterviewTurnView.from(turn, jsonCodec))
                .toList();
        List<InterviewTurnView> evaluated = turns.stream()
                .filter(turn -> "EVALUATED".equals(turn.status()) && turn.evaluation() != null
                        && turn.evaluation().updatesLearningState())
                .toList();
        BigDecimal totalScore = average(evaluated.stream()
                .map(turn -> turn.evaluation().totalScore()).toList());
        Map<String, Double> domainScores = evaluated.stream()
                .collect(Collectors.groupingBy(InterviewTurnView::category, LinkedHashMap::new,
                        Collectors.collectingAndThen(
                                Collectors.averagingInt(turn -> turn.evaluation().totalScore()),
                                value -> round(value))));

        LinkedHashSet<String> weakPoints = new LinkedHashSet<>();
        evaluated.forEach(turn -> weakPoints.addAll(turn.evaluation().missingKnowledgePoints()));
        List<InterviewKnowledgeMasteryEntity> mastery = masteryRepository
                .findAllByOrderByAverageScoreAscLastAnsweredAtAsc();
        mastery.stream()
                .filter(item -> "WEAK".equals(item.getMasteryLevel())
                        || item.getAverageScore().compareTo(BigDecimal.valueOf(60)) < 0)
                .forEach(item -> weakPoints.add(item.getKnowledgePoint()));

        LinkedHashSet<String> commonErrors = new LinkedHashSet<>();
        evaluated.forEach(turn -> commonErrors.addAll(turn.evaluation().misconceptions()));
        if (evaluated.stream().anyMatch(turn -> !turn.evaluation().missingKnowledgePoints().isEmpty())) {
            commonErrors.add("MISSING_KNOWLEDGE");
        }
        if (evaluated.stream().anyMatch(turn -> turn.evaluation().principleDepth() < 60)) {
            commonErrors.add("SHALLOW_PRINCIPLE");
        }
        List<String> reviewOrder = new ArrayList<>(weakPoints);
        reviewOrder.sort(Comparator.comparingInt(point -> point.length()));
        String advice = advice(totalScore, reviewOrder);

        InterviewReportEntity entity = new InterviewReportEntity(
                UUID.randomUUID().toString(), session.getId(), totalScore,
                jsonCodec.write(domainScores), jsonCodec.write(new ArrayList<>(weakPoints)),
                jsonCodec.write(new ArrayList<>(commonErrors)), jsonCodec.write(reviewOrder),
                advice, jsonCodec.write(turns), createdAt);
        return toReport(reportRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public InterviewReport findBySessionId(String sessionId) {
        return reportRepository.findBySessionId(sessionId)
                .map(this::toReport)
                .orElseThrow(() -> new IllegalStateException("面试报告尚未生成: " + sessionId));
    }

    private InterviewReport toReport(InterviewReportEntity entity) {
        List<InterviewTurnView> turns = readTurns(entity.getTurnsJson());
        return new InterviewReport(entity.getId(), entity.getSessionId(), entity.getTotalScore(),
                jsonCodec.readScores(entity.getDomainScoresJson()),
                jsonCodec.readStrings(entity.getWeakKnowledgePointsJson()),
                jsonCodec.readStrings(entity.getCommonErrorsJson()),
                jsonCodec.readStrings(entity.getReviewOrderJson()), entity.getNextTrainingAdvice(),
                turns, entity.getCreatedAt());
    }

    private List<InterviewTurnView> readTurns(String json) {
        // Turns are persisted as a JSON snapshot. The current service can use
        // the report response directly; malformed historical JSON is exposed
        // as an empty list rather than breaking the whole session lookup.
        try {
            var type = objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, InterviewTurnView.class);
            return objectMapper.readValue(json, type);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private BigDecimal average(List<Integer> scores) {
        if (scores.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(scores.stream().mapToInt(Integer::intValue).average().orElse(0))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private double round(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private String advice(BigDecimal totalScore, List<String> reviewOrder) {
        if (reviewOrder.isEmpty()) {
            return totalScore.doubleValue() >= 80
                    ? "基础掌握较好，下一次可以提高难度并增加场景化追问。"
                    : "继续保持答题记录，并补充每道题的原理、边界和实际场景。";
        }
        return "建议按以下顺序复习：" + String.join("、", reviewOrder)
                + "。复习时先回顾标准答案，再用自己的话完成一次限时口述。";
    }
}
