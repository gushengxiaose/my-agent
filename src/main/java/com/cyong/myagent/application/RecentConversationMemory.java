package com.cyong.myagent.application;

import com.cyong.myagent.domain.ConversationMessage;

import java.util.List;

public interface RecentConversationMemory {

    List<ConversationMessage> get(String conversationId);
    default List<ConversationMessage> get(String conversationId, java.time.Instant committedAt) { return get(conversationId); }
    default void append(String conversationId, List<ConversationMessage> messages, java.time.Instant expectedPrevious) {
        append(conversationId, messages);
    }

    void replace(String conversationId, List<ConversationMessage> messages);

    void append(String conversationId, List<ConversationMessage> messages);

    void delete(String conversationId);
}
