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
        for (String knowledgePoint : InterviewEvaluationSupport.knowledgePoints(question)) {
            var existing = repository.findByKnowledgeIdAndKnowledgePoint(question.id(), knowledgePoint);
            InterviewKnowledgeMasteryEntity mastery = existing.orElseGet(() -> new InterviewKnowledgeMasteryEntity(
                    question.id(), knowledgePoint, objectMapper, evaluation, answeredAt));
            if (existing.isPresent()) {
                mastery.record(evaluation, objectMapper, answeredAt);
            }
            repository.save(mastery);
        }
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
