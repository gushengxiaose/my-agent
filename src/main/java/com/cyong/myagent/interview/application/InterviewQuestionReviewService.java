package com.cyong.myagent.interview.application;

import com.cyong.myagent.domain.InterviewQuestion;
import com.cyong.myagent.application.QuestionRepository;
import com.cyong.myagent.infrastructure.persistence.InterviewQuestionReviewStateEntity;
import com.cyong.myagent.infrastructure.persistence.InterviewQuestionReviewStateJpaRepository;
import com.cyong.myagent.interview.domain.InterviewEvaluation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class InterviewQuestionReviewService {

    private final InterviewQuestionReviewStateJpaRepository repository;
    private final QuestionRepository questionRepository;
    private final Clock clock;

    @Autowired
    public InterviewQuestionReviewService(
            InterviewQuestionReviewStateJpaRepository repository,
            QuestionRepository questionRepository) {
        this(repository, questionRepository, Clock.systemUTC());
    }

    InterviewQuestionReviewService(InterviewQuestionReviewStateJpaRepository repository,
                                   QuestionRepository questionRepository,
                                   Clock clock) {
        this.repository = repository;
        this.questionRepository = questionRepository;
        this.clock = clock;
    }

    @Transactional
    public QuestionReviewSnapshot record(InterviewQuestion question,
                                         InterviewEvaluation evaluation,
                                         Instant reviewedAt) {
        if (question == null || evaluation == null || reviewedAt == null) {
            throw new IllegalArgumentException("题目、评价和复习时间不能为空");
        }
        if (!evaluation.updatesLearningState()) return null;
        reviewedAt = reviewedAt.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        InterviewQuestionReviewStateEntity state = repository.findById(question.id())
                .orElseGet(() -> new InterviewQuestionReviewStateEntity(question.id()));
        // Follow-ups are excluded by the caller. Early practice also must not
        // inflate repetitions; the ordinary mastery/evaluation is still recorded.
        if (state.getNextReviewAt() != null && reviewedAt.isBefore(state.getNextReviewAt())) {
            return toSnapshot(state);
        }
        Sm2Scheduler.State previous = new Sm2Scheduler.State(state.getRepetitions(),
                state.getIntervalDays(), state.getEaseFactor());
        Sm2Scheduler.Schedule schedule = Sm2Scheduler.schedule(previous,
                Sm2Scheduler.quality(evaluation), reviewedAt);
        state.apply(schedule);
        return toSnapshot(repository.save(state));
    }

    @Transactional(readOnly = true)
    public List<QuestionReviewSnapshot> findAll() {
        return repository.findAllByOrderByNextReviewAtAsc().stream()
                .map(this::toSnapshot)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> findDueQuestionIds() {
        return findDueQuestionIds(clock.instant());
    }

    @Transactional(readOnly = true)
    public List<String> findDueQuestionIds(Instant now) {
        return repository.findAllByNextReviewAtLessThanEqualOrderByNextReviewAtAsc(now).stream()
                .map(InterviewQuestionReviewStateEntity::getQuestionId)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InterviewReviewCard> findDueQuestions() {
        Instant now = clock.instant();
        Map<String, InterviewQuestion> questions = questionRepository.findAll().stream()
                .collect(Collectors.toMap(InterviewQuestion::id, Function.identity(), (left, right) -> left));
        return repository.findAllByNextReviewAtLessThanEqualOrderByNextReviewAtAsc(now).stream()
                .sorted(Comparator.comparing(InterviewQuestionReviewStateEntity::getNextReviewAt)
                        .thenComparing(Comparator.comparingInt(InterviewQuestionReviewStateEntity::getLapseCount).reversed())
                        .thenComparing(InterviewQuestionReviewStateEntity::getQuestionId))
                .map(state -> new InterviewReviewCard(questions.get(state.getQuestionId()), toSnapshot(state),
                        overdueDays(state.getNextReviewAt(), now)))
                .filter(card -> card.question() != null)
                .toList();
    }

    private long overdueDays(Instant nextReviewAt, Instant now) {
        return Math.max(0, Duration.between(nextReviewAt, now).toDays());
    }

    private QuestionReviewSnapshot toSnapshot(InterviewQuestionReviewStateEntity state) {
        return new QuestionReviewSnapshot(state.getQuestionId(), state.getRepetitions(),
                state.getIntervalDays(), state.getEaseFactor(), state.getNextReviewAt(),
                state.getLastReviewedAt(), state.getLastQuality(), state.getLapseCount());
    }
}
