package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewSessionJpaRepository extends JpaRepository<InterviewSessionEntity, String> {

    List<InterviewSessionEntity> findAllByOrderByUpdatedAtDesc();
    List<InterviewSessionEntity> findAllByOrderByUpdatedAtDesc(org.springframework.data.domain.Pageable pageable);
    List<InterviewSessionEntity> findAllByStatusAndUpdatedAtBefore(
            com.cyong.myagent.interview.domain.InterviewSessionStatus status, java.time.Instant before);
}
