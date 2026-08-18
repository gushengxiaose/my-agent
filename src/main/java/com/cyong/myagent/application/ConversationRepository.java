package com.cyong.myagent.application;

import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMessage;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository {

    Conversation save(Conversation conversation);

    List<Conversation> findAll();

    Optional<Conversation> findById(String conversationId);

    List<ConversationMessage> findMessages(String conversationId);

    List<ConversationMessage> findRecentMessages(String conversationId, int limit);

    void appendExchange(String conversationId, ConversationMessage userMessage, ConversationMessage assistantMessage);

    void deleteById(String conversationId);

    void deleteAll();
}
