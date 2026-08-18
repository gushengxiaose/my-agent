package com.cyong.myagent.application;

import java.util.List;

public record ConversationReply(
        String answer,
        List<QuestionReference> references
) {
    public ConversationReply {
        references = references == null ? List.of() : List.copyOf(references);
    }
}
