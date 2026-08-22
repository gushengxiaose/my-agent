package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentRunStepRepository extends JpaRepository<AgentRunStepEntity, Long> {

    List<AgentRunStepEntity> findByRunIdOrderBySequenceNoAsc(String runId);
}
