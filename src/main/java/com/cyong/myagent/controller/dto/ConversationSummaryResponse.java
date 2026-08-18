package com.cyong.myagent.controller.dto;

import com.cyong.myagent.domain.Conversation;

import java.time.Instant;

public record ConversationSummaryResponse(
        String id,
        String title,
        String mode,
        Instant createdAt,
        Instant updatedAt
) {
    public static ConversationSummaryResponse from(Conversation conversation) {
        return new ConversationSummaryResponse(
                conversation.id(),
                conversation.title(),
                conversation.mode().value(),
                conversation.createdAt(),
                conversation.updatedAt()
        );
    }
}
