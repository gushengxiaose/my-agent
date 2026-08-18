package com.cyong.myagent.domain;

import com.cyong.myagent.application.QuestionReference;

import java.time.Instant;
import java.util.List;

public record ConversationMessage(
        Long id,
        String conversationId,
        String role,
        String content,
        List<QuestionReference> references,
        Instant createdAt
) {
    public ConversationMessage {
        references = references == null ? List.of() : List.copyOf(references);
    }
}
