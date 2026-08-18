package com.cyong.myagent.controller.dto;

import com.cyong.myagent.domain.Conversation;
import com.cyong.myagent.domain.ConversationMessage;

import java.time.Instant;
import java.util.List;

public record ConversationDetailResponse(
        String id,
        String title,
        String mode,
        Instant createdAt,
        Instant updatedAt,
        List<ConversationMessageResponse> messages
) {
    public static ConversationDetailResponse from(Conversation conversation,
                                                  List<ConversationMessage> messages) {
        return new ConversationDetailResponse(
                conversation.id(),
                conversation.title(),
                conversation.mode().value(),
                conversation.createdAt(),
                conversation.updatedAt(),
                messages.stream().map(ConversationMessageResponse::from).toList()
        );
    }
}
