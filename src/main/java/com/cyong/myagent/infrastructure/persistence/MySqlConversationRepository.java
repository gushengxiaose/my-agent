package com.cyong.myagent.infrastructure.persistence;

import com.cyong.myagent.application.ConversationRepository;
import com.cyong.myagent.application.QuestionReference;
import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMessage;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class MySqlConversationRepository implements ConversationRepository {

    private static final TypeReference<List<QuestionReference>> REFERENCES_TYPE = new TypeReference<>() {
    };

    private final ConversationJpaRepository conversationJpaRepository;
    private final ChatMessageJpaRepository chatMessageJpaRepository;
    private final ObjectMapper objectMapper;

    public MySqlConversationRepository(ConversationJpaRepository conversationJpaRepository,
                                       ChatMessageJpaRepository chatMessageJpaRepository,
                                       ObjectMapper objectMapper) {
        this.conversationJpaRepository = conversationJpaRepository;
        this.chatMessageJpaRepository = chatMessageJpaRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public Conversation save(Conversation conversation) {
        return conversationJpaRepository.save(new ConversationEntity(conversation)).toDomain();
    }

    @Override
    public List<Conversation> findAll() {
        return conversationJpaRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(ConversationEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<Conversation> findById(String conversationId) {
        return conversationJpaRepository.findById(conversationId).map(ConversationEntity::toDomain);
    }

    @Override
    public List<ConversationMessage> findMessages(String conversationId) {
        return chatMessageJpaRepository.findByConversationIdOrderByCreatedAtAsc(conversationId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<ConversationMessage> findRecentMessages(String conversationId, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return chatMessageJpaRepository.findByConversationIdOrderByCreatedAtDesc(
                        conversationId,
                        PageRequest.of(0, limit)
                ).stream()
                .map(this::toDomain)
                .sorted(java.util.Comparator.comparing(ConversationMessage::createdAt))
                .toList();
    }

    @Override
    @Transactional
    public void appendExchange(String conversationId,
                               ConversationMessage userMessage,
                               ConversationMessage assistantMessage) {
        ConversationEntity conversation = conversationJpaRepository.findById(conversationId)
                .orElseThrow(() -> new EntityNotFoundException("会话不存在: " + conversationId));

        chatMessageJpaRepository.save(new ChatMessageEntity(
                userMessage,
                serializeReferences(userMessage.references())
        ));
        chatMessageJpaRepository.save(new ChatMessageEntity(
                assistantMessage,
                serializeReferences(assistantMessage.references())
        ));
        conversation.touch(assistantMessage.createdAt());
        conversationJpaRepository.save(conversation);
    }

    @Override
    @Transactional
    public void deleteById(String conversationId) {
        chatMessageJpaRepository.deleteByConversationId(conversationId);
        conversationJpaRepository.deleteById(conversationId);
    }

    @Override
    @Transactional
    public void deleteAll() {
        chatMessageJpaRepository.deleteAllInBatch();
        conversationJpaRepository.deleteAllInBatch();
    }

    private ConversationMessage toDomain(ChatMessageEntity entity) {
        return entity.toDomain(deserializeReferences(entity));
    }

    private List<QuestionReference> deserializeReferences(ChatMessageEntity entity) {
        if (entity.getReferencesJson() == null || entity.getReferencesJson().isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(entity.getReferencesJson(), REFERENCES_TYPE);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("无法解析聊天引用", exception);
        }
    }

    private String serializeReferences(List<QuestionReference> references) {
        try {
            return objectMapper.writeValueAsString(references == null ? List.of() : references);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("无法保存聊天引用", exception);
        }
    }
}
