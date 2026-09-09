package com.cyong.myagent.controller.dto;

import com.cyong.myagent.application.QuestionReference;

import java.util.List;

public record ConversationStreamDone(
        String runId,
        List<QuestionReference> references,
        boolean aiGenerated
) {
}
