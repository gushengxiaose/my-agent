package com.cyong.myagent.controller.dto;

import com.cyong.myagent.application.QuestionReference;
import com.cyong.myagent.domain.ConversationMessage;

import java.time.Instant;
import java.util.List;

public record ConversationMessageResponse(
        Long id,
        String role,
        String content,
        List<QuestionReference> references,
        Instant createdAt,
        boolean aiGenerated,
        String runId
) {
    public static ConversationMessageResponse from(ConversationMessage message) {
        return new ConversationMessageResponse(
                message.id(),
                message.role(),
                message.content(),
                message.references(),
                message.createdAt(),
                message.aiGenerated(),
                message.runId()
        );
    }
}
