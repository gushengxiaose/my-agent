package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InterviewReportJpaRepository extends JpaRepository<InterviewReportEntity, String> {

    Optional<InterviewReportEntity> findBySessionId(String sessionId);
}
