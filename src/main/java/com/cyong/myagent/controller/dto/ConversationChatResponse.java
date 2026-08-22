package com.cyong.myagent.controller.dto;

import com.cyong.myagent.application.ConversationReply;
import com.cyong.myagent.application.QuestionReference;

import java.util.List;

public record ConversationChatResponse(
        String answer,
        List<QuestionReference> references,
        boolean aiGenerated
) {
    public static ConversationChatResponse from(ConversationReply reply) {
        return new ConversationChatResponse(reply.answer(), reply.references(), reply.aiGenerated());
    }
}
