package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.InterviewKnowledgeMasteryEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewKnowledgeMasteryJpaRepository;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class InterviewKnowledgeMasteryService {

    private final InterviewKnowledgeMasteryJpaRepository repository;
    private final ObjectMapper objectMapper;
    private final InterviewJsonCodec jsonCodec;
    private final InterviewQuestionReviewService questionReviewService;

    public InterviewKnowledgeMasteryService(InterviewKnowledgeMasteryJpaRepository repository,
                                            ObjectMapper objectMapper,
                                            InterviewJsonCodec jsonCodec,
                                            InterviewQuestionReviewService questionReviewService) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.jsonCodec = jsonCodec;
        this.questionReviewService = questionReviewService;
    }

    @Transactional
    public void record(InterviewQuestion question, InterviewEvaluation evaluation, Instant answeredAt) {
        record(question, question.title(), evaluation, answeredAt);
    }

    @Transactional
    public void record(InterviewQuestion question, String askedQuestion,
                       InterviewEvaluation evaluation, Instant answeredAt) {
        if (!evaluation.updatesLearningState()) return;
        var scope = InterviewEvaluationSupport.focusKnowledgePoints(question, askedQuestion);
        var observed = scope.stream().filter(point -> mentions(evaluation.coveredKnowledgePoints(), point)
                || mentions(evaluation.missingKnowledgePoints(), point)).distinct().toList();
        if (observed.isEmpty()) return;
        var existing = repository.findAllByKnowledgeId(question.id()).stream().collect(
                java.util.stream.Collectors.toMap(InterviewKnowledgeMasteryEntity::getKnowledgePoint, item -> item));
        for (String point : observed) {
            int pointScore = mentions(evaluation.missingKnowledgePoints(), point) ? 0 : evaluation.totalScore();
            var mastery = existing.get(point);
            if (mastery == null) {
                mastery = new InterviewKnowledgeMasteryEntity(question.id(), point, objectMapper,
                        evaluation, answeredAt, pointScore);
            } else {
                mastery.record(evaluation, objectMapper, answeredAt, pointScore);
            }
            repository.save(mastery);
        }
    }

    private boolean mentions(List<String> observations, String point) {
        String normalized = point.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "");
        return observations.stream().anyMatch(value -> value.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("\\s+", "").contains(normalized));
    }

    @Transactional
    public QuestionReviewSnapshot recordReview(InterviewQuestion question, InterviewEvaluation evaluation,
                                                Instant answeredAt) {
        return questionReviewService.record(question, evaluation, answeredAt);
    }

    @Transactional(readOnly = true)
    public List<MasterySnapshot> findAll() {
        return repository.findAllByOrderByAverageScoreAscLastAnsweredAtAsc().stream()
                .map(entity -> new MasterySnapshot(
                        entity.getKnowledgeId(), entity.getKnowledgePoint(), entity.getAttemptCount(),
                        entity.getAverageScore(), entity.getLastAnsweredAt(),
                        jsonCodec.readStrings(entity.getErrorTypesJson()), entity.getMasteryLevel()))
                .toList();
    }
}
