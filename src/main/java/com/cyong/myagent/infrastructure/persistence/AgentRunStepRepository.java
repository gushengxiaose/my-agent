package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentRunStepRepository extends JpaRepository<AgentRunStepEntity, Long> {

    List<AgentRunStepEntity> findByRunIdOrderBySequenceNoAsc(String runId);
    interface Metrics { long getTotalTools(); long getSucceededTools(); }
    @org.springframework.data.jpa.repository.Query(value = """
        select count(*) as totalTools,
        coalesce(sum(case when status = 'SUCCEEDED' then 1 else 0 end),0) as succeededTools
        from agent_run_steps where type = 'tool'
        """, nativeQuery = true)
    Metrics aggregateMetrics();
}
