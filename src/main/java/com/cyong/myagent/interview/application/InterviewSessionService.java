package com.cyong.myagent.interview.application;

import com.cyong.myagent.application.AgentRunContext;
import com.cyong.myagent.application.AgentRunContextHolder;
import com.cyong.myagent.application.AgentRunService;
import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.infrastructure.persistence.InterviewSessionEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewSessionJpaRepository;
import com.cyong.myagent.infrastructure.persistence.InterviewTurnEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewTurnJpaRepository;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import com.cyong.myagent.interview.domain.InterviewSessionStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class InterviewSessionService {

    private static final String RUN_MODE = "interview_training";

    private final InterviewSessionJpaRepository sessionRepository;
    private final InterviewTurnJpaRepository turnRepository;
    private final QuestionRepository questionRepository;
    private final InterviewQuestionSelector questionSelector;
    private final InterviewAnswerEvaluator answerEvaluator;
    private final InterviewKnowledgeMasteryService masteryService;
    private final InterviewReportService reportService;
    private final InterviewJsonCodec jsonCodec;
    private final ObjectMapper objectMapper;
    private final AgentRunService agentRunService;
    private final AgentRunContextHolder contextHolder;
    private final Clock clock;

    @Autowired
    public InterviewSessionService(InterviewSessionJpaRepository sessionRepository,
                                   InterviewTurnJpaRepository turnRepository,
                                   QuestionRepository questionRepository,
                                   InterviewQuestionSelector questionSelector,
                                   InterviewAnswerEvaluator answerEvaluator,
                                   InterviewKnowledgeMasteryService masteryService,
                                   InterviewReportService reportService,
                                   InterviewJsonCodec jsonCodec,
                                   ObjectMapper objectMapper,
                                   AgentRunService agentRunService,
                                   AgentRunContextHolder contextHolder) {
        this(sessionRepository, turnRepository, questionRepository, questionSelector, answerEvaluator,
                masteryService, reportService, jsonCodec, objectMapper, agentRunService, contextHolder,
                Clock.systemUTC());
    }

    InterviewSessionService(InterviewSessionJpaRepository sessionRepository,
                            InterviewTurnJpaRepository turnRepository,
                            QuestionRepository questionRepository,
                            InterviewQuestionSelector questionSelector,
                            InterviewAnswerEvaluator answerEvaluator,
                            InterviewKnowledgeMasteryService masteryService,
                            InterviewReportService reportService,
                            InterviewJsonCodec jsonCodec,
                            ObjectMapper objectMapper,
                            AgentRunService agentRunService,
                            AgentRunContextHolder contextHolder,
                            Clock clock) {
        this.sessionRepository = sessionRepository;
        this.turnRepository = turnRepository;
        this.questionRepository = questionRepository;
        this.questionSelector = questionSelector;
        this.answerEvaluator = answerEvaluator;
        this.masteryService = masteryService;
        this.reportService = reportService;
        this.jsonCodec = jsonCodec;
        this.objectMapper = objectMapper;
        this.agentRunService = agentRunService;
        this.contextHolder = contextHolder;
        this.clock = clock;
    }

    @Transactional
    public InterviewSessionView create(String targetRole, String direction,
                                       String difficulty, int totalQuestions) {
        validateText(targetRole, "targetRole");
        validateText(direction, "direction");
        validateText(difficulty, "difficulty");
        if (totalQuestions < 1 || totalQuestions > 20) {
            throw new IllegalArgumentException("totalQuestions 必须在 1 到 20 之间");
        }

        Instant now = clock.instant();
        InterviewSessionEntity session = sessionRepository.save(new InterviewSessionEntity(
                UUID.randomUUID().toString(), targetRole.trim(), direction.trim(), difficulty.trim(),
                totalQuestions, now));
        AgentRunContext run = startRun("开始面试: " + targetRole + ", " + direction);
        try {
            InterviewQuestionSelector.SelectionCriteria criteria = criteria(session, Set.of(), List.of());
            List<InterviewQuestion> ragCandidates = executeStep(run, "rag", "rag_retrieval",
                    () -> questionSelector.retrieveCandidates(criteria));
            InterviewQuestion question = executeStep(run, "selection", "question_selection",
                    () -> questionSelector.select(criteria, ragCandidates));
            session.selectQuestion(question, 1, clock.instant());
            sessionRepository.save(session);
            turnRepository.save(new InterviewTurnEntity(session.getId(), 1, question,
                    question.title(), false, clock.instant()));
            succeed(run);
            return toView(session);
        } catch (RuntimeException exception) {
            fail(run, "INTERVIEW_CREATE_FAILED", exception.getMessage());
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<InterviewSessionView> findAll() {
        return sessionRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(this::toView)
                .toList();
    }

    @Transactional
    public InterviewSessionView createReview(int limit) {
        AgentRunContext run = startRun("创建到期复习题单");
        try {
            List<InterviewQuestion> plan = executeStep(run, "selection", "due_review_selection",
                    () -> questionSelector.reviewPlan(limit));
            if (plan.isEmpty()) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.CONFLICT, "当前没有到期题目，可先进行正式面试训练");
            }
            Instant now = clock.instant();
            InterviewSessionEntity session = new InterviewSessionEntity(UUID.randomUUID().toString(),
                    "Java 知识复习", "到期复习", "按原题难度", plan.size(), now);
            session.setReviewQuestionIdsJson(jsonCodec.write(plan.stream().map(InterviewQuestion::id).toList()));
            InterviewQuestion first = plan.get(0);
            session.selectQuestion(first, 1, now);
            sessionRepository.save(session);
            turnRepository.save(new InterviewTurnEntity(session.getId(), 1, first, first.title(), false, now));
            succeed(run);
            return toView(session);
        } catch (RuntimeException exception) {
            fail(run, "REVIEW_CREATE_FAILED", exception.getMessage());
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public InterviewSessionView findById(String sessionId) {
        return toView(findSession(sessionId));
    }

    @Transactional
    public InterviewAnswerResult submitAnswer(String sessionId, String userAnswer) {
        validateText(userAnswer, "answer");
        InterviewSessionEntity session = findSession(sessionId);
        require(session, InterviewSessionStatus.WAITING_FOR_ANSWER, "提交回答");
        InterviewTurnEntity turn = latestTurn(sessionId);
        if (turn.getStatus().name().equals("EVALUATED")) {
            throw new InterviewSessionStateException(sessionId, session.getStatus(), "重复提交当前题目");
        }
        InterviewQuestion question = findQuestion(turn.getKnowledgeId());
        int previousFollowUps = followUpsBeforeCurrent(sessionId, turn);
        int followUpsUsed = previousFollowUps + (turn.isFollowUp() ? 1 : 0);
        session.evaluating(clock.instant());
        sessionRepository.save(session);

        AgentRunContext run = startRun(userAnswer.trim());
        try {
            InterviewQuestionSelector.SelectionCriteria retrievalCriteria = criteria(
                    session, Set.of(), List.of(turn.getQuestionTitle()));
            List<InterviewQuestion> ragCandidates = executeStep(run, "rag", "rag_retrieval",
                    () -> questionSelector.retrieveCandidates(retrievalCriteria));
            // RAG is the evidence path. The stable question id is retained as
            // the final source of truth so a similar result cannot change the turn.
            if (ragCandidates.stream().noneMatch(item -> item.id().equals(question.id()))) {
                ragCandidates = List.of(question);
            }
            InterviewQuestion standardQuestion = question;
            List<InterviewQuestion> finalRagCandidates = ragCandidates;
            InterviewEvaluationResult evaluated = evaluateWithContext(run, standardQuestion,
                    turn.getQuestionText(), userAnswer);
            boolean followUpRequired = InterviewFollowUpPolicy.shouldAskFollowUp(
                    evaluated.evaluation(), followUpsUsed)
                    && !coversPreviousMissingPoints(sessionId, turn, userAnswer);
            InterviewEvaluation evaluation = followUpRequired || !evaluated.evaluation().needsFollowUp()
                    ? evaluated.evaluation()
                    : evaluated.evaluation().endFollowUp(
                    InterviewFollowUpPolicy.endReason(evaluated.evaluation(), followUpsUsed));
            turn.recordAnswer(userAnswer.trim(), evaluation,
                    objectMapper, clock.instant());
            turnRepository.save(turn);
            masteryService.record(standardQuestion, evaluation, clock.instant());
            QuestionReviewSnapshot review = turn.isFollowUp() ? null
                    : executeStep(run, "review", "review_scheduling",
                    () -> masteryService.recordReview(standardQuestion, evaluation, turn.getAnsweredAt()));
            boolean completed = shouldComplete(session, sessionId) && !followUpRequired;
            if (followUpRequired) {
                session.followUp(clock.instant());
            } else if (completed) {
                session.complete(averageScore(sessionId), clock.instant());
                executeStep(run, "report", "report_generation",
                        () -> reportService.generate(session, turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId)));
            } else {
                session.waitingForNext(clock.instant());
            }
            sessionRepository.save(session);
            if (agentRunService != null) {
                agentRunService.recordQualitySignals(run, !finalRagCandidates.isEmpty(),
                        !(answerEvaluator instanceof DeterministicInterviewAnswerEvaluator));
                agentRunService.succeed(run);
            }
            return new InterviewAnswerResult(toView(session),
                    InterviewTurnView.from(turn, jsonCodec), evaluation, completed,
                    !completed, run == null ? null : run.runId(), review);
        } catch (RuntimeException exception) {
            fail(run, "INTERVIEW_EVALUATION_FAILED", exception.getMessage());
            session.waitingForNext(clock.instant());
            sessionRepository.save(session);
            throw exception;
        }
    }

    @Transactional
    public InterviewSessionView next(String sessionId) {
        InterviewSessionEntity session = findSession(sessionId);
        requireNotCompleted(session, "继续下一题");
        InterviewTurnEntity latest = latestTurn(sessionId);
        if (latest.getStatus().name().equals("ASKED")) {
            throw new InterviewSessionStateException(sessionId, session.getStatus(), "继续下一题");
        }

        AgentRunContext run = startRun("继续面试: " + sessionId);
        try {
            if (session.getStatus() == InterviewSessionStatus.FOLLOW_UP) {
                InterviewQuestion question = findQuestion(latest.getKnowledgeId());
                InterviewTurnView previous = InterviewTurnView.from(latest, jsonCodec);
                String followUpQuestion = executeStep(run, "follow_up", "follow_up_generation", () ->
                        previous.evaluation() == null
                                ? "请进一步解释这道题的原理和应用场景。"
                                : previous.evaluation().recommendedFollowUpQuestion());
                int sequence = latest.getSequenceNo() + 1;
                session.selectFollowUp(followUpQuestion, sequence, clock.instant());
                sessionRepository.save(session);
                turnRepository.save(new InterviewTurnEntity(sessionId, sequence, question,
                        followUpQuestion, true, clock.instant()));
                succeed(run);
                return toView(session);
            }

            Set<String> completedIds = new HashSet<>(turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId)
                    .stream().map(InterviewTurnEntity::getKnowledgeId).toList());
            List<String> missing = InterviewTurnView.from(latest, jsonCodec).evaluation() == null
                    ? List.of() : InterviewTurnView.from(latest, jsonCodec).evaluation().missingKnowledgePoints();
            InterviewQuestionSelector.SelectionCriteria criteria = criteria(session, completedIds, missing);
            InterviewQuestion nextQuestion;
            if (session.isDailyReview()) {
                nextQuestion = executeStep(run, "selection", "due_review_selection",
                        () -> questionSelector.selectPlanned(
                                jsonCodec.readStrings(session.getReviewQuestionIdsJson()), completedIds));
            } else {
                List<InterviewQuestion> ragCandidates = executeStep(run, "rag", "rag_retrieval",
                        () -> questionSelector.retrieveCandidates(criteria));
                nextQuestion = executeStep(run, "selection", "question_selection",
                        () -> questionSelector.select(criteria, ragCandidates));
            }
            int sequence = latest.getSequenceNo() + 1;
            session.selectQuestion(nextQuestion, sequence, clock.instant());
            sessionRepository.save(session);
            turnRepository.save(new InterviewTurnEntity(sessionId, sequence, nextQuestion,
                    nextQuestion.title(), false, clock.instant()));
            succeed(run);
            return toView(session);
        } catch (RuntimeException exception) {
            fail(run, "INTERVIEW_NEXT_FAILED", exception.getMessage());
            throw exception;
        }
    }

    @Transactional
    public InterviewSessionView finish(String sessionId) {
        InterviewSessionEntity session = findSession(sessionId);
        if (session.getStatus() == InterviewSessionStatus.COMPLETED) {
            return toView(session);
        }
        List<InterviewTurnEntity> turns = turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId);
        session.complete(averageScore(sessionId), clock.instant());
        sessionRepository.save(session);
        AgentRunContext run = startRun("结束面试并生成报告");
        try {
            executeStep(run, "report", "report_generation",
                    () -> reportService.generate(session, turns));
            succeed(run);
            return toView(session);
        } catch (RuntimeException exception) {
            fail(run, "INTERVIEW_REPORT_FAILED", exception.getMessage());
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public InterviewReport report(String sessionId) {
        InterviewSessionEntity session = findSession(sessionId);
        if (session.getStatus() != InterviewSessionStatus.COMPLETED) {
            throw new InterviewSessionStateException(sessionId, session.getStatus(), "查看面试报告");
        }
        return reportService.findBySessionId(sessionId);
    }

    private InterviewEvaluationResult evaluateWithContext(AgentRunContext run,
                                                          InterviewQuestion question,
                                                          String askedQuestion,
                                                          String answer) {
        Supplier<InterviewEvaluationResult> action = () -> new InterviewEvaluationResult(
                answerEvaluator.evaluate(question, askedQuestion, answer));
        if (contextHolder == null) {
            return executeStep(run, "evaluation", "answer_evaluation", action);
        }
        return contextHolder.execute(run, () -> executeStep(run, "evaluation", "answer_evaluation", action));
    }

    private boolean shouldComplete(InterviewSessionEntity session, String sessionId) {
        long answeredMainQuestions = turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId).stream()
                .filter(turn -> !turn.isFollowUp() && turn.getStatus().name().equals("EVALUATED"))
                .count();
        return answeredMainQuestions >= session.getTotalQuestions();
    }

    private int followUpsBeforeCurrent(String sessionId, InterviewTurnEntity currentTurn) {
        List<InterviewTurnEntity> turns = turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId);
        int count = consecutiveFollowUps(turns);
        return currentTurn.isFollowUp() ? Math.max(0, count - 1) : count;
    }

    private boolean coversPreviousMissingPoints(String sessionId,
                                                InterviewTurnEntity currentTurn,
                                                String userAnswer) {
        if (!currentTurn.isFollowUp()) {
            return false;
        }

        List<InterviewTurnEntity> turns = turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId);
        InterviewTurnEntity previous = turns.stream()
                .filter(turn -> turn.getSequenceNo() < currentTurn.getSequenceNo())
                .max(java.util.Comparator.comparingInt(InterviewTurnEntity::getSequenceNo))
                .orElse(null);
        if (previous == null || previous.getTotalScore() == null) {
            return false;
        }

        List<String> missingPoints = InterviewTurnView.from(previous, jsonCodec)
                .evaluation() == null
                ? List.of()
                : InterviewTurnView.from(previous, jsonCodec).evaluation().missingKnowledgePoints();
        return !missingPoints.isEmpty()
                && missingPoints.stream().allMatch(point -> containsNormalized(userAnswer, point));
    }

    private boolean containsNormalized(String text, String expected) {
        if (text == null || expected == null || text.isBlank() || expected.isBlank()) {
            return false;
        }
        return InterviewEvaluationSupport.normalize(text)
                .contains(InterviewEvaluationSupport.normalize(expected));
    }

    private BigDecimal averageScore(String sessionId) {
        return BigDecimal.valueOf(turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId).stream()
                .filter(turn -> turn.getTotalScore() != null)
                .mapToInt(turn -> turn.getTotalScore())
                .average().orElse(0.0)).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private InterviewSessionEntity findSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId 不能为空");
        }
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> new InterviewSessionNotFoundException(sessionId));
    }

    private InterviewTurnEntity latestTurn(String sessionId) {
        return turnRepository.findFirstBySessionIdOrderBySequenceNoDesc(sessionId)
                .orElseThrow(() -> new IllegalStateException("面试会话没有题目轮次: " + sessionId));
    }

    private InterviewQuestion findQuestion(String knowledgeId) {
        return questionRepository.findAll().stream()
                .filter(question -> question.id().equals(knowledgeId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("题库中不存在知识库 ID: " + knowledgeId));
    }

    private InterviewSessionView toView(InterviewSessionEntity session) {
        List<InterviewTurnEntity> turns = turnRepository.findBySessionIdOrderBySequenceNoAsc(session.getId());
        InterviewTurnEntity latest = turns.isEmpty() ? null : turns.get(turns.size() - 1);
        int answered = (int) turns.stream()
                .filter(turn -> !turn.isFollowUp() && turn.getStatus().name().equals("EVALUATED"))
                .count();
        return InterviewSessionView.from(session,
                latest == null ? null : InterviewTurnView.from(latest, jsonCodec), answered,
                latest == null || !latest.isFollowUp() ? 0 : consecutiveFollowUps(turns));
    }

    private int consecutiveFollowUps(List<InterviewTurnEntity> turns) {
        int count = 0;
        for (int index = turns.size() - 1; index >= 0; index--) {
            if (!turns.get(index).isFollowUp()) {
                break;
            }
            count++;
        }
        return count;
    }

    private InterviewQuestionSelector.SelectionCriteria criteria(InterviewSessionEntity session,
                                                                  Set<String> completed,
                                                                  List<String> missing) {
        return new InterviewQuestionSelector.SelectionCriteria(session.getTargetRole(), session.getDirection(),
                session.getDifficulty(), completed, missing);
    }

    private void require(InterviewSessionEntity session, InterviewSessionStatus expected, String action) {
        if (session.getStatus() != expected) {
            throw new InterviewSessionStateException(session.getId(), session.getStatus(), action);
        }
    }

    private void requireNotCompleted(InterviewSessionEntity session, String action) {
        if (session.getStatus() == InterviewSessionStatus.COMPLETED) {
            throw new InterviewSessionStateException(session.getId(), session.getStatus(), action);
        }
    }

    private void validateText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " 不能为空");
        }
    }

    private AgentRunContext startRun(String message) {
        return agentRunService == null ? null : agentRunService.start(null, RUN_MODE, message);
    }

    private <T> T executeStep(AgentRunContext run, String type, String name, Supplier<T> action) {
        return agentRunService == null ? action.get() : agentRunService.executeStep(run, type, name, action);
    }

    private void succeed(AgentRunContext run) {
        if (agentRunService != null) {
            agentRunService.succeed(run);
        }
    }

    private void fail(AgentRunContext run, String code, String message) {
        if (agentRunService != null) {
            agentRunService.fail(run, code, message);
        }
    }

    private record InterviewEvaluationResult(com.cyong.myagent.interview.domain.InterviewEvaluation evaluation) {
    }
}
