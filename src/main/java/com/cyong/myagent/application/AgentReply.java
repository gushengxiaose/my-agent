package com.cyong.myagent.application;

import com.cyong.myagent.domain.QuestionReference;

import java.util.List;

public record AgentReply(AgentIntent intent,
                         String answer,
                         List<QuestionReference> references) {
}
