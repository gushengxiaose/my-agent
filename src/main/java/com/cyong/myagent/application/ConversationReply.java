package com.cyong.myagent.application;

import java.util.List;

public record ConversationReply(
        String answer,
        List<QuestionReference> references,
        boolean aiGenerated
) {
    public ConversationReply {
        references = references == null ? List.of() : List.copyOf(references);
    }

    public ConversationReply(String answer, List<QuestionReference> references) {
        this(answer, references, false);
    }
}
