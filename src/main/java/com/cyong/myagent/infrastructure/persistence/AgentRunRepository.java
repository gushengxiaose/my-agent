package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AgentRunRepository extends JpaRepository<AgentRunEntity, String> {
    interface Metrics {
        long getTotalRuns(); long getSucceededRuns(); long getFailedRuns(); long getMeasuredRuns();
        long getInterviewRuns(); long getGroundedInterviewRuns(); long getGeneratedRuns();
        long getRatedRuns(); long getPositiveRatings(); double getAverageDuration();
    }
    @Query(value = """
        select count(*) as totalRuns,
        coalesce(sum(case when status = 'SUCCEEDED' then 1 else 0 end),0) as succeededRuns,
        coalesce(sum(case when status = 'FAILED' then 1 else 0 end),0) as failedRuns,
        coalesce(sum(case when status = 'SUCCEEDED' and ai_generated is not null then 1 else 0 end),0) as measuredRuns,
        coalesce(sum(case when status = 'SUCCEEDED' and mode in ('interview','interview_training') and ai_generated is not null then 1 else 0 end),0) as interviewRuns,
        coalesce(sum(case when status = 'SUCCEEDED' and mode in ('interview','interview_training') and ai_generated is not null and grounded_answer = true then 1 else 0 end),0) as groundedInterviewRuns,
        coalesce(sum(case when status = 'SUCCEEDED' and ai_generated = true then 1 else 0 end),0) as generatedRuns,
        count(feedback_score) as ratedRuns,
        coalesce(sum(case when feedback_score = 1 then 1 else 0 end),0) as positiveRatings,
        coalesce(avg(duration_ms),0) as averageDuration
        from agent_runs
        """, nativeQuery = true)
    Metrics aggregateMetrics();
}
