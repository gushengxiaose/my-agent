package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewTurnJpaRepository extends JpaRepository<InterviewTurnEntity, String> {

    List<InterviewTurnEntity> findBySessionIdOrderBySequenceNoAsc(String sessionId);

    Optional<InterviewTurnEntity> findFirstBySessionIdOrderBySequenceNoDesc(String sessionId);
    interface Counts {
        String getSessionId(); long getAnsweredQuestions(); int getLatestSequence(); int getLastMainSequence();
    }
    interface Summary {
        String getId(); String getSessionId(); int getSequenceNo(); String getKnowledgeId();
        String getQuestionTitle(); String getQuestionText(); String getCategory(); String getDifficulty();
        boolean getFollowUp(); com.cyong.myagent.interview.domain.InterviewTurnStatus getStatus();
        java.time.Instant getAskedAt();
    }
    @org.springframework.data.jpa.repository.Query(value = """
        select session_id as sessionId,
        sum(case when follow_up = false and status = 'EVALUATED' then 1 else 0 end) as answeredQuestions,
        max(sequence_no) as latestSequence,
        max(case when follow_up = false then sequence_no else 0 end) as lastMainSequence
        from interview_turns where session_id in (:ids) group by session_id
        """, nativeQuery = true)
    List<Counts> summarizeSessions(@org.springframework.data.repository.query.Param("ids") List<String> ids);

    @org.springframework.data.jpa.repository.Query("""
        select t.id as id, t.sessionId as sessionId, t.sequenceNo as sequenceNo, t.knowledgeId as knowledgeId,
        t.questionTitle as questionTitle, t.questionText as questionText, t.category as category,
        t.difficulty as difficulty, t.followUp as followUp, t.status as status, t.askedAt as askedAt
        from InterviewTurnEntity t where t.sessionId in (:ids)
        and t.sequenceNo = (select max(u.sequenceNo) from InterviewTurnEntity u where u.sessionId = t.sessionId)
        """)
    List<Summary> latestSummaries(@org.springframework.data.repository.query.Param("ids") List<String> ids);
}
