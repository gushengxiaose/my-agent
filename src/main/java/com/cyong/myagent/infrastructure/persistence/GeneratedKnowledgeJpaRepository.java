package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GeneratedKnowledgeJpaRepository extends JpaRepository<GeneratedKnowledgeEntity, String> {

    List<GeneratedKnowledgeEntity> findAllByOrderByCreatedAtAsc();
}
