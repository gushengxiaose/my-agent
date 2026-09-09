package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewTurnJpaRepository extends JpaRepository<InterviewTurnEntity, String> {

    List<InterviewTurnEntity> findBySessionIdOrderBySequenceNoAsc(String sessionId);

    Optional<InterviewTurnEntity> findFirstBySessionIdOrderBySequenceNoDesc(String sessionId);
}
