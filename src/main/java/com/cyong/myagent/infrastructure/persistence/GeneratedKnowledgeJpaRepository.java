package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.application.KnowledgeReviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GeneratedKnowledgeJpaRepository extends JpaRepository<GeneratedKnowledgeEntity, String> {

    List<GeneratedKnowledgeEntity> findTop20ByStatusAndPublicationStateOrderByCreatedAtAsc(
            KnowledgeReviewStatus status, String publicationState);

    List<GeneratedKnowledgeEntity> findAllByStatusOrderByCreatedAtAsc(KnowledgeReviewStatus status);
}
