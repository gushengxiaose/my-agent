package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewKnowledgeMasteryJpaRepository extends JpaRepository<InterviewKnowledgeMasteryEntity, Long> {

    Optional<InterviewKnowledgeMasteryEntity> findByKnowledgeIdAndKnowledgePoint(String knowledgeId,
                                                                                    String knowledgePoint);

    List<InterviewKnowledgeMasteryEntity> findAllByOrderByAverageScoreAscLastAnsweredAtAsc();
}
