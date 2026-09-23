package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface InterviewQuestionReviewStateJpaRepository
        extends JpaRepository<InterviewQuestionReviewStateEntity, String> {

    List<InterviewQuestionReviewStateEntity> findAllByNextReviewAtLessThanEqualOrderByNextReviewAtAsc(
            Instant now);

    List<InterviewQuestionReviewStateEntity> findAllByOrderByNextReviewAtAsc();
}
