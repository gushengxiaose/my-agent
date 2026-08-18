package com.cyong.myagent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConversationJpaRepository extends JpaRepository<ConversationEntity, String> {

    List<ConversationEntity> findAllByOrderByUpdatedAtDesc();
}
