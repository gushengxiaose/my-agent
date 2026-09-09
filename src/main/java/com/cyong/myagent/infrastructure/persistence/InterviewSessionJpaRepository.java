package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewSessionJpaRepository extends JpaRepository<InterviewSessionEntity, String> {

    List<InterviewSessionEntity> findAllByOrderByUpdatedAtDesc();
}
