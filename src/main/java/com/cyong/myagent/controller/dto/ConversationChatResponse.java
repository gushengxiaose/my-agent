package com.cyong.myagent.controller.dto;

import com.cyong.myagent.application.ConversationReply;
import com.cyong.myagent.application.QuestionReference;

import java.util.List;

public record ConversationChatResponse(
        String runId,
        String answer,
        List<QuestionReference> references,
        boolean aiGenerated
) {
    public static ConversationChatResponse from(ConversationReply reply) {
        return new ConversationChatResponse(reply.runId(), reply.answer(), reply.references(), reply.aiGenerated());
    }
}
