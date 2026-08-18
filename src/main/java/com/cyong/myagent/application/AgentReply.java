package com.cyong.myagent.application;

import java.util.List;

public record AgentReply(AgentIntent intent,
                         String answer,
                         List<QuestionReference> references) {
}
