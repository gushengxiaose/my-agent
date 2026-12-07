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
import org.springframework.beans.factory.ObjectProvider;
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
    @Autowired private com.cyong.myagent.application.TransactionBoundary transactions;
    @Autowired private ObjectProvider<ResumeScenarioQuestionGenerator> scenarioGenerators;
    private <T> T inTransaction(Supplier<T> action) {
        return transactions == null ? action.get() : transactions.required(action);
    }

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

    public InterviewSessionView create(String targetRole, String direction,
                                       String difficulty, int totalQuestions) {
        return create(targetRole, direction, difficulty, totalQuestions, null);
    }

    public InterviewSessionView create(String targetRole, String direction,
                                       String difficulty, int totalQuestions, String resumeContext) {
        com.cyong.myagent.application.InputLimits.text(targetRole, "targetRole", 120);
        com.cyong.myagent.application.InputLimits.text(direction, "direction", 120);
        if (!List.of("简单", "中等", "困难").contains(difficulty)) throw new IllegalArgumentException("难度取值无效");
        if (totalQuestions < 1 || totalQuestions > 20) {
            throw new IllegalArgumentException("totalQuestions 必须在 1 到 20 之间");
        }
        var session = new InterviewSessionEntity(UUID.randomUUID().toString(), targetRole.trim(),
                direction.trim(), difficulty.trim(), totalQuestions, clock.instant());
        if (resumeContext != null && !resumeContext.isBlank()) {
            com.cyong.myagent.application.InputLimits.text(resumeContext, "resumeContext", 4000);
            session.setResumeContext(resumeContext.strip());
        }
        AgentRunContext run = startRun("开始面试: " + targetRole + ", " + direction);
        try {
            var criteria = criteria(session, Set.of(), List.of());
            var candidates = executeStep(run, "rag", "rag_retrieval",
                    () -> questionSelector.retrieveCandidates(criteria));
            var question = executeStep(run, "selection", "question_selection",
                    () -> questionSelector.select(criteria, candidates));
            var view = inTransaction(() -> {
                session.selectQuestion(question, 1, clock.instant());
                sessionRepository.save(session);
                var turn = turnRepository.save(new InterviewTurnEntity(session.getId(), 1, question,
                        question.title(), false, clock.instant()));
                return toView(session, List.of(turn));
            });
            succeed(run);
            return view;
        } catch (RuntimeException exception) {
            fail(run, "INTERVIEW_CREATE_FAILED", exception.getClass().getSimpleName());
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<InterviewSessionView> findAll() { return findAll(0, 20); }

    @Transactional(readOnly = true)
    public List<InterviewSessionView> findAll(int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new IllegalArgumentException("分页范围无效");
        var sessions = sessionRepository.findAllByOrderByUpdatedAtDesc(org.springframework.data.domain.PageRequest.of(page, size));
        if (sessions.isEmpty()) return List.of();
        var ids = sessions.stream().map(InterviewSessionEntity::getId).toList();
        var counts = turnRepository.summarizeSessions(ids).stream().collect(java.util.stream.Collectors.toMap(
                InterviewTurnJpaRepository.Counts::getSessionId, item -> item));
        var latest = turnRepository.latestSummaries(ids).stream().collect(java.util.stream.Collectors.toMap(
                InterviewTurnJpaRepository.Summary::getSessionId, item -> item));
        return sessions.stream().map(session -> {
            var last = latest.get(session.getId()); var summary = counts.get(session.getId());
            var turn = last == null ? null : new InterviewTurnView(last.getId(), last.getSequenceNo(),
                    last.getKnowledgeId(), last.getQuestionTitle(), last.getQuestionText(), last.getCategory(),
                    last.getDifficulty(), last.getFollowUp(), null, last.getStatus().name(), null, last.getAskedAt(), null, null);
            return InterviewSessionView.from(session, turn, summary == null ? 0 : (int) summary.getAnsweredQuestions(),
                    summary == null ? 0 : summary.getLatestSequence() - summary.getLastMainSequence());
        }).toList();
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

    public InterviewAnswerResult submitAnswer(String sessionId, String userAnswer) {
        validateText(userAnswer, "answer");
        if (userAnswer.length() > 8000) throw new IllegalArgumentException("回答不能超过8000字符");
        AnswerClaim claim = inTransaction(() -> {
            var session = findSession(sessionId);
            require(session, InterviewSessionStatus.WAITING_FOR_ANSWER, "提交回答");
            var turn = latestTurn(sessionId);
            if (turn.getStatus() == com.cyong.myagent.interview.domain.InterviewTurnStatus.EVALUATED)
                throw new InterviewSessionStateException(sessionId, session.getStatus(), "重复提交当前题目");
            String token = UUID.randomUUID().toString();
            session.claimEvaluation(token, clock.instant());
            sessionRepository.save(session);
            InterviewQuestion question = turn.getScenarioQuestionJson() == null ? findQuestion(turn.getKnowledgeId())
                    : jsonCodec.readScenarioQuestion(turn.getScenarioQuestionJson());
            return new AnswerClaim(sessionId, turn.getId(), token, question, turn.getQuestionText());
        });
        AgentRunContext run = startRun(userAnswer.trim());
        try {
            if (!isScenario(claim.question())) {
                executeStep(run, "rag", "rag_retrieval", () -> questionSelector.retrieveCandidates(
                        new InterviewQuestionSelector.SelectionCriteria("", claim.question().category(),
                                claim.question().difficult(), Set.of(), List.of(claim.question().title()))));
            }
            var evaluation = evaluateWithContext(run, claim.question(), claim.askedQuestion(), userAnswer).evaluation();
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException("评分已取消");
            InterviewAnswerResult result;
            try {
                result = inTransaction(() -> completeAnswer(claim, userAnswer, evaluation, run));
            } catch (org.springframework.dao.OptimisticLockingFailureException
                     | org.springframework.dao.DataIntegrityViolationException conflict) {
                // Retry only the rolled-back DB finalization; never pay for another model invocation.
                result = inTransaction(() -> completeAnswer(claim, userAnswer, evaluation, run));
            }
            if (agentRunService != null) {
                agentRunService.recordQualitySignals(run, !isScenario(claim.question()),
                        evaluation.source() == com.cyong.myagent.interview.domain.EvaluationSource.MODEL);
                agentRunService.succeed(run);
            }
            return result;
        } catch (RuntimeException exception) {
            try {
                inTransaction(() -> {
                    var session = findSession(sessionId);
                    if (claim.token().equals(session.getEvaluationToken())) {
                        session.waitingForNext(clock.instant());
                        sessionRepository.save(session);
                    }
                    return null;
                });
            } catch (RuntimeException recoveryFailure) {
                // The persisted lease is recovered by recoverAbandonedEvaluations after the deadline.
            }
            fail(run, "INTERVIEW_EVALUATION_FAILED", exception.getClass().getSimpleName());
            throw exception;
        }
    }

    private InterviewAnswerResult completeAnswer(AnswerClaim claim, String userAnswer,
                                                  InterviewEvaluation raw, AgentRunContext run) {
        var session = findSession(claim.sessionId());
        if (session.getStatus() != InterviewSessionStatus.EVALUATING
                || !claim.token().equals(session.getEvaluationToken())) {
            throw new InterviewSessionStateException(claim.sessionId(), session.getStatus(), "过期的评分结果");
        }
        List<InterviewTurnEntity> turns = turnRepository.findBySessionIdOrderBySequenceNoAsc(claim.sessionId());
        var turn = turns.stream().filter(item -> item.getId().equals(claim.turnId())).findFirst().orElseThrow();
        int followUpsUsed = followUpsBeforeCurrent(turns, turn) + (turn.isFollowUp() ? 1 : 0);
        boolean switchTopic = !session.isDailyReview() && InterviewFollowUpPolicy.shouldSwitchTopic(raw);
        boolean scenario = isScenario(claim.question());
        boolean followUpRequired = !switchTopic && !scenario && InterviewFollowUpPolicy.shouldAskFollowUp(raw, followUpsUsed)
                && !coversPreviousMissingPoints(turns, turn, userAnswer);
        InterviewEvaluation evaluation = followUpRequired || !raw.needsFollowUp() ? raw
                : raw.endFollowUp(switchTopic || scenario ? "" : InterviewFollowUpPolicy.endReason(raw, followUpsUsed));
        turn.recordAnswer(userAnswer.trim(), evaluation, objectMapper, clock.instant());
        if (!evaluation.updatesLearningState()) {
            turn.awaitRetry();
            turnRepository.save(turn);
            session.waitingForNext(clock.instant());
            sessionRepository.save(session);
            return new InterviewAnswerResult(toView(session, turns), InterviewTurnView.from(turn, jsonCodec),
                    evaluation, false, false, run == null ? null : run.runId(), null);
        }
        turnRepository.save(turn);
        if (!scenario) masteryService.record(claim.question(), turn.getQuestionText(), evaluation, clock.instant());
        QuestionReviewSnapshot review = turn.isFollowUp() || scenario ? null : executeStep(run, "review", "review_scheduling",
                () -> masteryService.recordReview(claim.question(), evaluation, turn.getAnsweredAt()));
        boolean completed = shouldComplete(session, turns) && !followUpRequired;
        if (followUpRequired) session.followUp(clock.instant());
        else if (completed) {
            session.complete(averageScore(turns), clock.instant());
            executeStep(run, "report", "report_generation", () -> reportService.generate(session, turns));
        } else session.waitingForNext(clock.instant());
        sessionRepository.save(session);
        return new InterviewAnswerResult(toView(session, turns), InterviewTurnView.from(turn, jsonCodec),
                evaluation, completed, !completed, run == null ? null : run.runId(), review);
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void recoverAbandonedEvaluations() {
        inTransaction(() -> {
            for (var session : sessionRepository.findAllByStatusAndUpdatedAtBefore(
                    InterviewSessionStatus.EVALUATING, clock.instant().minusSeconds(180))) {
                session.waitingForNext(clock.instant());
                sessionRepository.save(session);
            }
            return null;
        });
    }

    private record AnswerClaim(String sessionId, String turnId, String token,
                               InterviewQuestion question, String askedQuestion) { }

    public InterviewSessionView next(String sessionId) {
        NextSnapshot snapshot = inTransaction(() -> {
            var session = findSession(sessionId);
            requireNotCompleted(session, "继续下一题");
            var latest = latestTurn(sessionId);
            if (session.getStatus() == InterviewSessionStatus.EVALUATING
                    || latest.getStatus() != com.cyong.myagent.interview.domain.InterviewTurnStatus.EVALUATED) {
                throw new InterviewSessionStateException(sessionId, session.getStatus(), "继续下一题");
            }
            var turns = turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId);
            Set<String> completed = new HashSet<>(turns.stream().map(InterviewTurnEntity::getKnowledgeId).toList());
            var evaluation = InterviewTurnView.from(latest, jsonCodec).evaluation();
            boolean switchTopic = !session.isDailyReview() && InterviewFollowUpPolicy.shouldSwitchTopic(evaluation);
            var criteria = criteria(session, completed,
                    switchTopic || evaluation == null ? List.of() : evaluation.missingKnowledgePoints());
            if (switchTopic) {
                criteria = new InterviewQuestionSelector.SelectionCriteria(criteria.targetRole(), criteria.direction(),
                        criteria.difficulty(), completed, List.of(), latest.getCategory());
            }
            return new NextSnapshot(session.getCurrentTurnNo(), session.getStatus(), latest.getKnowledgeId(),
                    evaluation == null ? "请进一步解释这道题的原理和应用场景。" : evaluation.recommendedFollowUpQuestion(),
                    session.isDailyReview(), jsonCodec.readStrings(session.getReviewQuestionIdsJson()),
                    criteria, switchTopic && shouldComplete(session, turns),
                    switchTopic ? session.getResumeContext() : null,
                    switchTopic && session.getResumeContext() != null
                            ? turns.stream().map(turn -> new ResumeScenarioQuestionGenerator.AskedQuestion(
                                    turn.getCategory(), turn.getQuestionText())).toList()
                            : List.of());
        });
        if (snapshot.completeInsteadOfFollowingUp()) {
            return inTransaction(() -> {
                requireCurrentTurn(sessionId, snapshot);
                return finish(sessionId);
            });
        }
        AgentRunContext run = startRun("继续面试: " + sessionId);
        try {
            boolean followUp = snapshot.status() == InterviewSessionStatus.FOLLOW_UP
                    && snapshot.criteria().previousCategory().isBlank();
            InterviewQuestion question;
            if (followUp) question = findQuestion(snapshot.knowledgeId());
            else if (snapshot.dailyReview()) {
                question = executeStep(run, "selection", "due_review_selection", () ->
                        questionSelector.selectPlanned(snapshot.reviewIds(), snapshot.criteria().completedKnowledgeIds()));
            } else {
                question = selectNextQuestion(snapshot, run);
            }
            String questionText = followUp ? snapshot.followUpQuestion() : question.title();
            var view = inTransaction(() -> {
                var session = requireCurrentTurn(sessionId, snapshot);
                int sequence = snapshot.turnNo() + 1;
                if (followUp) session.selectFollowUp(questionText, sequence, clock.instant());
                else session.selectQuestion(question, sequence, clock.instant());
                sessionRepository.save(session);
                var turn = new InterviewTurnEntity(sessionId, sequence, question, questionText, followUp, clock.instant());
                if (isScenario(question)) turn.setScenarioQuestionJson(jsonCodec.write(question));
                turnRepository.save(turn);
                return toView(session);
            });
            succeed(run);
            return view;
        } catch (RuntimeException exception) {
            fail(run, "INTERVIEW_NEXT_FAILED", exception.getClass().getSimpleName());
            throw exception;
        }
    }

    private record NextSnapshot(int turnNo, InterviewSessionStatus status, String knowledgeId,
                                String followUpQuestion, boolean dailyReview, List<String> reviewIds,
                                InterviewQuestionSelector.SelectionCriteria criteria,
                                boolean completeInsteadOfFollowingUp, String resumeContext,
                                List<ResumeScenarioQuestionGenerator.AskedQuestion> askedQuestions) { }

    private InterviewQuestion selectNextQuestion(NextSnapshot snapshot, AgentRunContext run) {
        var generator = snapshot.resumeContext() == null || scenarioGenerators == null
                ? null : scenarioGenerators.getIfAvailable();
        if (generator != null) {
            var scenario = generator.generate(snapshot.resumeContext(), snapshot.criteria(), snapshot.askedQuestions());
            if (scenario.isPresent()) return scenario.get();
        }
        var candidates = executeStep(run, "rag", "rag_retrieval",
                () -> questionSelector.retrieveCandidates(snapshot.criteria()));
        return executeStep(run, "selection", "question_selection",
                () -> questionSelector.select(snapshot.criteria(), candidates));
    }

    private boolean isScenario(InterviewQuestion question) {
        return ResumeScenarioQuestionGenerator.SOURCE.equals(question.sourceFile());
    }

    private InterviewSessionEntity requireCurrentTurn(String sessionId, NextSnapshot snapshot) {
        var session = findSession(sessionId);
        if (session.getCurrentTurnNo() != snapshot.turnNo() || session.getStatus() != snapshot.status()) {
            throw new InterviewSessionStateException(sessionId, session.getStatus(), "会话已更新，请刷新后重试");
        }
        return session;
    }

    @Transactional
    public InterviewSessionView finish(String sessionId) {
        InterviewSessionEntity session = findSession(sessionId);
        if (session.getStatus() == InterviewSessionStatus.EVALUATING)
            throw new InterviewSessionStateException(sessionId, session.getStatus(), "评分进行中，请稍后结束");
        if (session.getStatus() == InterviewSessionStatus.COMPLETED) {
            return toView(session);
        }
        List<InterviewTurnEntity> turns = turnRepository.findBySessionIdOrderBySequenceNoAsc(sessionId);
        session.complete(averageScore(turns), clock.instant());
        sessionRepository.save(session);
        AgentRunContext run = startRun("结束面试并生成报告");
        try {
            executeStep(run, "report", "report_generation",
                    () -> reportService.generate(session, turns));
            succeed(run);
            return toView(session, turns);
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

    private boolean shouldComplete(InterviewSessionEntity session, List<InterviewTurnEntity> turns) {
        long answeredMainQuestions = turns.stream()
                .filter(turn -> !turn.isFollowUp() && turn.getStatus() == com.cyong.myagent.interview.domain.InterviewTurnStatus.EVALUATED)
                .count();
        return answeredMainQuestions >= session.getTotalQuestions();
    }

    private int followUpsBeforeCurrent(List<InterviewTurnEntity> turns, InterviewTurnEntity currentTurn) {
        int count = consecutiveFollowUps(turns);
        return currentTurn.isFollowUp() ? Math.max(0, count - 1) : count;
    }

    private boolean coversPreviousMissingPoints(List<InterviewTurnEntity> turns,
                                                InterviewTurnEntity currentTurn,
                                                String userAnswer) {
        if (!currentTurn.isFollowUp()) {
            return false;
        }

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

    private BigDecimal averageScore(List<InterviewTurnEntity> turns) {
        return BigDecimal.valueOf(turns.stream()
                .filter(turn -> turn.getStatus() == com.cyong.myagent.interview.domain.InterviewTurnStatus.EVALUATED
                        && turn.getTotalScore() != null)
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
        return questionRepository.findById(knowledgeId)
                .orElseThrow(() -> new IllegalStateException("题库中不存在知识库 ID: " + knowledgeId));
    }

    private InterviewSessionView toView(InterviewSessionEntity session) {
        List<InterviewTurnEntity> turns = turnRepository.findBySessionIdOrderBySequenceNoAsc(session.getId());
        return toView(session, turns);
    }

    private InterviewSessionView toView(InterviewSessionEntity session, List<InterviewTurnEntity> turns) {
        InterviewTurnEntity latest = turns.isEmpty() ? null : turns.get(turns.size() - 1);
        int answered = (int) turns.stream()
                .filter(turn -> !turn.isFollowUp() && turn.getStatus() == com.cyong.myagent.interview.domain.InterviewTurnStatus.EVALUATED)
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
