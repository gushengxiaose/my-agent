package com.cyong.myagent.application;

import com.cyong.myagent.domain.ConversationMessage;

import java.util.List;

public interface RecentConversationMemory {

    List<ConversationMessage> get(String conversationId);

    void replace(String conversationId, List<ConversationMessage> messages);

    void append(String conversationId, List<ConversationMessage> messages);

    void delete(String conversationId);
}
