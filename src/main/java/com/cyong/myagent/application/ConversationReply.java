package com.cyong.myagent.application;

import com.cyong.myagent.domain.QuestionReference;

import java.util.List;

public record ConversationReply(
        String runId,
        String answer,
        List<QuestionReference> references,
        boolean aiGenerated
) {
    public ConversationReply {
        references = references == null ? List.of() : List.copyOf(references);
    }

    public ConversationReply(String answer, List<QuestionReference> references) {
        this(null, answer, references, false);
    }

    public ConversationReply(String answer, List<QuestionReference> references, boolean aiGenerated) {
        this(null, answer, references, aiGenerated);
    }
}
